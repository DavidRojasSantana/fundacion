import csv
import json
import os
import re
import unicodedata
import urllib.error
import urllib.request
from pathlib import Path
from typing import Any, Dict, List, Optional, Tuple

import joblib
import numpy as np
import psycopg
from docx import Document
from fastapi import FastAPI, HTTPException
from pydantic import BaseModel, Field
from pypdf import PdfReader
from sklearn.compose import ColumnTransformer
from sklearn.ensemble import RandomForestClassifier
from sklearn.feature_extraction.text import HashingVectorizer
from sklearn.model_selection import train_test_split
from sklearn.pipeline import Pipeline
from sklearn.preprocessing import OneHotEncoder

app = FastAPI(title="Fundacion AI & ML Conversational Microservice", version="2.1.0")

DATABASE_URL = os.getenv(
    "DATABASE_URL",
    "postgresql://fundacion_user:FundacionDev2026!@postgres:5432/fundacion_db",
)
ENV_GEMINI_API_KEY = os.getenv("GEMINI_API_KEY", "").strip()
ENV_GEMINI_MODEL = os.getenv("GEMINI_MODEL", "gemini-2.5-flash").strip()

MODELOS_DIR = Path(os.getenv("MODELOS_ML_DIR", "/app/modelos_ml"))
MODELOS_DIR.mkdir(parents=True, exist_ok=True)

VECTORIZADOR_128 = HashingVectorizer(
    n_features=128, alternate_sign=False, norm="l2", ngram_range=(1, 2)
)

STOPWORDS_GENERALES = {
    "hola", "buenos", "buenas", "dias", "tardes", "noches", "gracias", "ayuda",
    "consulta", "consultar", "pregunta", "preguntar", "puntual", "tengo", "quiero",
    "quisiera", "saber", "puedo", "puede", "pueden", "debo", "hacer", "hago",
    "como", "cual", "cuales", "donde", "cuando", "quien", "porque", "para",
    "este", "esta", "estos", "estas", "eso", "esto", "aqui", "alli", "sobre",
    "entre", "desde", "hasta", "hace", "tiene", "tienen", "noto", "notado",
    "edad", "anos", "meses", "semana", "semanas", "menos", "tiempo", "mucho",
    "poco", "poquito", "algo", "algun", "alguna", "algunos", "algunas", "otro",
    "otra", "otros", "otras", "hijo", "hija", "nino", "nina", "bebe", "adulto",
    "persona", "casa", "clase", "colegio", "favor", "orientacion", "asistente",
    "guia", "guias", "documento", "documentos", "resumen", "principal", "principales",
    "recomendacion", "recomendaciones", "indica", "indican", "consiste", "trata",
    "tratan", "tema", "temas", "informacion", "explica", "explicar", "dame",
    "decirme", "cuenta", "cuentame", "profundizar", "detalle", "detalles",
}


class IndexarSolicitud(BaseModel):
    chatIaId: int
    documentoId: int
    rutaArchivo: str
    formato: str


class ConsultaSolicitud(BaseModel):
    chatIaId: int
    especialidad: str
    rangoEdad: str
    areaConsulta: str
    sintomas: str
    tiempoEvolucion: str
    preguntaAdicional: Optional[str] = None
    disclaimer: str


class MensajeTurno(BaseModel):
    rol: str  # "user" | "assistant"
    contenido: str


class ConversarSolicitud(BaseModel):
    chatIaId: int
    nombreChat: str = "Asistente Orientativo"
    especialidad: str = "Orientación General"
    descripcionChat: str = ""
    mensajes: List[MensajeTurno] = Field(default_factory=list)
    disclaimer: str = ""
    geminiApiKey: Optional[str] = None
    geminiModel: Optional[str] = None


def normalizar_ascii(texto: str) -> str:
    nfd = unicodedata.normalize("NFD", (texto or "").lower())
    return "".join(c for c in nfd if unicodedata.category(c) != "Mn")


def extraer_palabras_tematicas(texto: str) -> List[str]:
    limpio = normalizar_ascii(texto)
    tokens = re.findall(r"[a-z]{4,}", limpio)
    return [t for t in tokens if t not in STOPWORDS_GENERALES]


def vector_a_literal_pg(texto: str) -> str:
    matriz = VECTORIZADOR_128.transform([texto]).toarray()[0]
    valores = ",".join(f"{float(v):.6f}" for v in matriz)
    return f"[{valores}]"


def extraer_texto_archivo(ruta: Path, formato: str) -> str:
    fmt = formato.upper()
    if fmt == "PDF":
        lector = PdfReader(str(ruta))
        paginas = [p.extract_text() or "" for p in lector.pages]
        return "\n".join(paginas).strip()
    if fmt == "DOCX":
        doc = Document(str(ruta))
        return "\n".join(p.text for p in doc.paragraphs).strip()
    return ruta.read_text(encoding="utf-8-sig", errors="ignore").strip()


def fragmentar_texto(texto: str, tamano: int = 550, solapamiento: int = 90) -> List[str]:
    limpio = " ".join(texto.split())
    if not limpio:
        return []
    bloques: List[str] = []
    inicio = 0
    while inicio < len(limpio):
        fin = min(len(limpio), inicio + tamano)
        bloques.append(limpio[inicio:fin])
        if fin == len(limpio):
            break
        inicio = max(inicio + 1, fin - solapamiento)
    return bloques


def entrenar_si_es_csv_estructurado(chat_id: int, ruta_csv: Path) -> Optional[Dict[str, Any]]:
    columnas_req = {"rango_edad", "area_consulta", "sintomas", "tiempo_evolucion", "nivel_prioridad"}
    filas: List[Dict[str, str]] = []
    with ruta_csv.open("r", encoding="utf-8-sig", errors="ignore") as f:
        muestra = f.readline()
        delim = ";" if muestra.count(";") > muestra.count(",") else ","
        f.seek(0)
        lector = csv.DictReader(f, delimiter=delim)
        if not lector.fieldnames or not columnas_req.issubset({c.strip() for c in lector.fieldnames if c}):
            return None
        for r in lector:
            filas.append({k.strip(): (v or "").strip() for k, v in r.items() if k})

    if len(filas) < 8:
        return None

    X = np.array(
        [[r["rango_edad"], r["area_consulta"], r["tiempo_evolucion"], r["sintomas"]] for r in filas],
        dtype=object,
    )
    y = np.array([r["nivel_prioridad"] for r in filas], dtype=object)

    preproc = ColumnTransformer(
        transformers=[
            ("cat", OneHotEncoder(handle_unknown="ignore"), [0, 1, 2]),
            ("txt", HashingVectorizer(n_features=64, alternate_sign=False), 3),
        ]
    )
    modelo = Pipeline([
        ("prep", preproc),
        ("clf", RandomForestClassifier(n_estimators=80, random_state=42)),
    ])

    X_train, X_test, y_train, y_test = train_test_split(X, y, test_size=0.2, random_state=42)
    modelo.fit(X_train, y_train)
    exactitud = float(modelo.score(X_test, y_test)) if len(X_test) > 0 else 1.0

    destino = MODELOS_DIR / f"modelo_chat_{chat_id}.joblib"
    joblib.dump(modelo, destino)
    return {"registros": len(filas), "exactitudValidacion": round(exactitud * 100, 2)}


def obtener_estado_documental_chat(chat_id: int) -> Tuple[int, List[str], bool, int]:
    """
    Devuelve (docs_indexados, nombres_archivos, tiene_csv_indexado, total_fragmentos)
    filtrando ESTRICTAMENTE por chat_ia_id.
    """
    try:
        with psycopg.connect(DATABASE_URL) as conn:
            cur_docs = conn.execute(
                "SELECT nombre_archivo, UPPER(formato) FROM ai_documentos "
                "WHERE chat_ia_id = %s AND estado_indexacion = 'INDEXED' ORDER BY id",
                (chat_id,),
            )
            filas_docs = cur_docs.fetchall()
            nombres = [f[0] for f in filas_docs]
            tiene_csv = any(f[1] == "CSV" for f in filas_docs)

            cur_frags = conn.execute(
                "SELECT COUNT(*) FROM ai_fragmentos_documento WHERE chat_ia_id = %s",
                (chat_id,),
            )
            fila_f = cur_frags.fetchone()
            total_frags = int(fila_f[0]) if fila_f else 0
            return len(filas_docs), nombres, tiene_csv, total_frags
    except Exception:
        return 0, [], False, 0


def contar_documentos_indexados(chat_id: int) -> int:
    docs, _, _, _ = obtener_estado_documental_chat(chat_id)
    return docs


def tiene_modelo_ml_activo(chat_id: int, tiene_csv_indexado: bool) -> bool:
    return tiene_csv_indexado and (MODELOS_DIR / f"modelo_chat_{chat_id}.joblib").exists()


def predecir_prioridad_desde_campos(
    chat_id: int, rango_edad: str, area_consulta: str, tiempo_evolucion: str, sintomas: str
) -> Optional[str]:
    ruta_modelo = MODELOS_DIR / f"modelo_chat_{chat_id}.joblib"
    if not ruta_modelo.exists():
        return None
    try:
        modelo = joblib.load(ruta_modelo)
        entrada = np.array(
            [[rango_edad, area_consulta, tiempo_evolucion, sintomas]],
            dtype=object,
        )
        pred = modelo.predict(entrada)
        return str(pred[0])
    except Exception:
        return None


# ---------------------------------------------------------------------------
# Limpieza de Fragmentos RAG y Verificacion Estricta de Relevancia Documental
# ---------------------------------------------------------------------------

PATRON_RUIDO_PDF = re.compile(
    r"(RECIMUNDO[^.;]*|ISSN[:\s]*[\d\-X]+|doi[:\s]*\S+|https?://\S+|Creative Commons[^.;]*|"
    r"VOL\.\s*\d+[^.;]*|N[°º]\s*\d+[^.;]*|Recibido:\s*[\d/\-]+|Aceptado:\s*[\d/\-]+|Publicado:\s*[\d/\-]+)",
    re.IGNORECASE,
)


def limpiar_fragmento_legible(frag: str, formato: str = "PDF") -> str:
    """Extrae oraciones limpias y legibles del documento propio del asistente."""
    if formato.upper() == "CSV":
        lineas_csv = [ln.strip() for ln in frag.splitlines() if ln.strip() and "nivel_prioridad" not in ln.lower()]
        texto_plano = " ".join(lineas_csv) if lineas_csv else frag
        resumen_csv = re.sub(r"\s+", " ", texto_plano).strip(" ,;-")[:220]
        return (resumen_csv + ".") if len(resumen_csv) >= 18 else ""

    sin_ruido = PATRON_RUIDO_PDF.sub(" ", frag)
    sin_ruido = re.sub(r"\s+", " ", sin_ruido).strip(" .,-;•")
    if not sin_ruido:
        return ""

    candidatas = re.split(r"(?<=[.!?])\s+", sin_ruido)
    limpias: List[str] = []
    for oracion in candidatas:
        o = oracion.strip(" ,;-")
        if len(o) < 18 or len(o) > 300:
            continue
        palabras = o.split()
        mayus = sum(1 for p in palabras if len(p) > 3 and p.isupper())
        if len(palabras) >= 5 and (mayus / len(palabras)) > 0.45:
            continue
        if not o[0].isupper() and formato.upper() == "PDF" and len(candidatas) > 2:
            m = re.search(r"[A-ZÁÉÍÓÚÑ][^.]{18,}", o)
            if not m:
                continue
            o = m.group(0)
        if o[-1] not in ".!?":
            o += "."
        limpias.append(o)

    if limpias:
        return " ".join(limpias[:2])

    resumen = sin_ruido[:240].strip(" ,;-")
    if len(resumen) > 180 and " " in resumen:
        resumen = resumen.rsplit(" ", 1)[0]
    if len(resumen) >= 15:
        return resumen if resumen[-1] in ".!?" else (resumen + ".")
    return ""


def verificar_relevancia_en_corpus_chat(chat_id: int, palabras_tematicas: List[str], max_similitud_usuario: float) -> bool:
    """
    Verifica si las palabras tematicas de la consulta tienen sustento real en el vocabulario
    de los fragmentos indexados de ESTE chat_ia_id (evita responder temas ajenos al PDF/TXT propio).
    """
    if not palabras_tematicas:
        return True

    try:
        with psycopg.connect(DATABASE_URL) as conn:
            cur = conn.execute(
                "SELECT contenido FROM ai_fragmentos_documento WHERE chat_ia_id = %s",
                (chat_id,),
            )
            corpus_norm = normalizar_ascii(" ".join(f[0] for f in cur.fetchall()))
    except Exception:
        return False

    if not corpus_norm:
        return False

    vocab_corpus = set(re.findall(r"[a-z]{4,}", corpus_norm))
    if not vocab_corpus:
        return False

    coincidencias = 0
    for p in set(palabras_tematicas):
        if p in vocab_corpus:
            coincidencias += 1
            continue
        if len(p) >= 6:
            pref = p[:6]
            if any(w.startswith(pref) for w in vocab_corpus):
                coincidencias += 1
        elif len(p) == 5:
            pref = p[:4]
            if any(w.startswith(pref) and len(w) <= 8 for w in vocab_corpus):
                coincidencias += 1

    return coincidencias >= 1


def buscar_evidencias_rag(
    chat_id: int, consulta_usuario: str, consulta_expandida: str, limite: int = 5
) -> Tuple[List[str], List[str], float]:
    """
    Devuelve (ideas_limpias, fuentes_citadas, max_similitud_usuario)
    consultando EXCLUSIVAMENTE ai_fragmentos_documento WHERE chat_ia_id = chat_id.
    """
    vec_expandido = vector_a_literal_pg(consulta_expandida)
    vec_usuario = vector_a_literal_pg(consulta_usuario)
    filas: List[Tuple[str, str, str, float]] = []

    with psycopg.connect(DATABASE_URL) as conn:
        cur = conn.execute(
            "SELECT f.contenido, d.nombre_archivo, UPPER(d.formato), "
            "(1 - (f.embedding <=> %s::vector)) AS sim_usr "
            "FROM ai_fragmentos_documento f "
            "JOIN ai_documentos d ON d.id = f.documento_id "
            "WHERE f.chat_ia_id = %s AND d.estado_indexacion = 'INDEXED' AND UPPER(d.formato) <> 'CSV' "
            "ORDER BY f.embedding <=> %s::vector LIMIT %s",
            (vec_usuario, chat_id, vec_expandido, limite),
        )
        filas = [(r[0], r[1], r[2], float(r[3] or 0.0)) for r in cur.fetchall()]

        if not filas:
            cur2 = conn.execute(
                "SELECT f.contenido, d.nombre_archivo, UPPER(d.formato), "
                "(1 - (f.embedding <=> %s::vector)) AS sim_usr "
                "FROM ai_fragmentos_documento f "
                "JOIN ai_documentos d ON d.id = f.documento_id "
                "WHERE f.chat_ia_id = %s AND d.estado_indexacion = 'INDEXED' "
                "ORDER BY f.embedding <=> %s::vector LIMIT %s",
                (vec_usuario, chat_id, vec_expandido, limite),
            )
            filas = [(r[0], r[1], r[2], float(r[3] or 0.0)) for r in cur2.fetchall()]

    max_sim = max((r[3] for r in filas), default=0.0)
    ideas: List[str] = []
    fuentes_citadas: List[str] = []
    vistas = set()

    for contenido, nombre_archivo, formato, _ in filas:
        limpia = limpiar_fragmento_legible(contenido, formato)
        llave = limpia[:60].lower()
        if limpia and llave not in vistas:
            vistas.add(llave)
            ideas.append(limpia)
            fuentes_citadas.append(f"[{nombre_archivo}] {limpia}")

    return ideas, fuentes_citadas, max_sim


def analizar_contexto_conversacion(mensajes_usuario: List[str], especialidad: str) -> Dict[str, Any]:
    texto_total = " ".join(mensajes_usuario)
    t = texto_total.lower()

    # 1. Detectar rango de edad (util si el asistente cuenta con modelo ML CSV entrenado)
    rango_edad: Optional[str] = None
    for etiqueta in ["0-2 años", "3-5 años", "6-12 años", "13-17 años", "18-59 años", "60+ años"]:
        if etiqueta in t:
            rango_edad = etiqueta
            break
    if not rango_edad:
        if re.search(r"\b(\d{1,2})\s*mes(es)?\b", t) and any(
            p in t for p in ["bebé", "bebe", "niño", "nino", "niña", "hijo", "hija", "lactante"]
        ):
            rango_edad = "0-2 años"
        else:
            m_edad = re.search(
                r"\b(?:tiene|de|edad)\s*(\d{1,2})\s*a[ñn]os?\b|\b(\d{1,2})\s*a[ñn]os?\s*(?:de edad)?\b",
                t,
            )
            if m_edad:
                n = int(m_edad.group(1) or m_edad.group(2))
                if n <= 2:
                    rango_edad = "0-2 años"
                elif n <= 5:
                    rango_edad = "3-5 años"
                elif n <= 12:
                    rango_edad = "6-12 años"
                elif n <= 17:
                    rango_edad = "13-17 años"
                elif n <= 59:
                    rango_edad = "18-59 años"
                else:
                    rango_edad = "60+ años"

    # 2. Detectar tiempo de evolucion
    tiempo: Optional[str] = None
    if "menos de 1 mes" in t or any(
        p in t for p in ["esta semana", "hace dias", "hace días", "hace poco", "ayer", "hace una semana"]
    ):
        tiempo = "Menos de 1 mes"
    elif "más de 6 meses" in t or "mas de 6 meses" in t or any(
        p in t for p in ["un año", "1 año", "dos años", "2 años", "desde siempre", "mucho tiempo", "8 meses"]
    ):
        tiempo = "Más de 6 meses"
    elif "1 a 6 meses" in t or re.search(r"\bhace\s*[1-6]\s*mes(es)?\b", t):
        tiempo = "1 a 6 meses"

    # 3. Distinguir saludo corto de consulta real
    saludos_puros = {
        "hola", "buenos dias", "buenos días", "buenas tardes", "buenas noches",
        "gracias", "ok", "vale", "listo",
    }
    ultimo = mensajes_usuario[-1].strip().lower()
    es_saludo_puro = len(mensajes_usuario) == 1 and (ultimo in saludos_puros or len(ultimo) <= 4)

    palabras_ultimo = extraer_palabras_tematicas(mensajes_usuario[-1])
    palabras_historial = extraer_palabras_tematicas(texto_total)

    return {
        "rangoEdad": rango_edad,
        "areaConsulta": especialidad.strip() or "Consulta Documental",
        "tiempoEvolucion": tiempo,
        "esSaludoPuro": es_saludo_puro,
        "tieneConsulta": not es_saludo_puro,
        "sintomasTexto": texto_total[-700:],
        "palabrasUltimo": palabras_ultimo,
        "palabrasHistorial": palabras_historial,
    }


def llamar_gemini_api(
    api_key: str,
    modelo_nombre: str,
    especialidad: str,
    nombre_chat: str,
    descripcion_chat: str,
    mensajes: List[MensajeTurno],
    ctx: Dict[str, Any],
    prioridad_ml: Optional[str],
    fuentes_rag: List[str],
    nombres_archivos: List[str],
) -> Optional[str]:
    if not api_key or not fuentes_rag:
        return None

    contexto_rag = "\n".join(f"- {fuente}" for fuente in fuentes_rag)
    estado_ml = (
        f"Prioridad calculada por el modelo Machine Learning entrenado de este chat: {prioridad_ml}."
        if prioridad_ml
        else "Este asistente no aplica triaje ML en este turno."
    )

    instruccion_sistema = (
        f"Eres '{nombre_chat}', asistente conversacional de la especialidad '{especialidad}' ({descripcion_chat}).\n"
        "REGLAS OBLIGATORIAS DE AISLAMIENTO RAG:\n"
        "1. RESPONDE ÚNICAMENTE CON BASE EN LOS FRAGMENTOS DOCUMENTALES OFICIALES DE ESTE ASISTENTE LISTADOS ABAJO.\n"
        "2. SI LA CONSULTA DEL USUARIO NO TIENE RELACIÓN CON LOS FRAGMENTOS LISTADOS ABAJO, indica claramente que esa información no se encuentra en los documentos cargados en este asistente y NO uses conocimiento externo ni de otros asistentes.\n"
        "3. Sé conversacional, claro y breve (máximo 4 a 6 líneas o un párrafo corto con 2-3 viñetas) y termina con 1 pregunta breve de seguimiento sobre el tema documental.\n"
        "4. No diagnostiques enfermedades ni recetes medicamentos.\n\n"
        f"ARCHIVOS CARGADOS EN ESTE ASISTENTE: {', '.join(nombres_archivos)}\n"
        f"TRIAJE ML: {estado_ml}\n"
        f"FRAGMENTOS DOCUMENTALES EXCLUSIVOS DE '{nombre_chat}':\n{contexto_rag}"
    )

    contenidos_gemini: List[Dict[str, Any]] = []
    for m in mensajes[-10:]:
        rol_g = "model" if m.rol == "assistant" else "user"
        texto_m = (m.contenido or "").strip()
        if not texto_m:
            continue
        if contenidos_gemini and contenidos_gemini[-1]["role"] == rol_g:
            contenidos_gemini[-1]["parts"][0]["text"] += "\n" + texto_m
        elif not contenidos_gemini and rol_g == "model":
            continue
        else:
            contenidos_gemini.append({"role": rol_g, "parts": [{"text": texto_m}]})

    if not contenidos_gemini:
        return None

    cuerpo = {
        "system_instruction": {"parts": [{"text": instruccion_sistema}]},
        "contents": contenidos_gemini,
        "generationConfig": {
            "temperature": 0.25,
            "maxOutputTokens": 400,
        },
    }

    modelo_limpio = (modelo_nombre or "gemini-2.5-flash").strip()
    url = f"https://generativelanguage.googleapis.com/v1beta/models/{modelo_limpio}:generateContent?key={api_key}"
    req = urllib.request.Request(
        url,
        data=json.dumps(cuerpo).encode("utf-8"),
        headers={"Content-Type": "application/json"},
        method="POST",
    )
    try:
        with urllib.request.urlopen(req, timeout=14) as resp:
            datos = json.loads(resp.read().decode("utf-8"))
            candidatos = datos.get("candidates") or []
            if not candidatos:
                return None
            partes = candidatos[0].get("content", {}).get("parts") or []
            texto = "".join(p.get("text", "") for p in partes).strip()
            return texto or None
    except Exception:
        return None


def generar_respuesta_rag_estricta_local(
    nombre_chat: str,
    especialidad: str,
    descripcion_chat: str,
    num_turnos_usuario: int,
    ctx: Dict[str, Any],
    tiene_ml: bool,
    prioridad_ml: Optional[str],
    ideas_rag: List[str],
    nombres_archivos: List[str],
) -> Tuple[str, List[str]]:
    """
    Motor conversacional local 100% fundamentado en los documentos cargados de ESTE asistente.
    NUNCA utiliza diccionarios clinicos pregrabados ni informacion ajena a sus propios archivos.
    """
    lista_archivos_txt = ", ".join(nombres_archivos[:3])

    if ctx["esSaludoPuro"]:
        msg = (
            f"¡Hola! Soy **{nombre_chat}** (**{especialidad}**). {descripcion_chat}\n\n"
            f"Respondo únicamente con base en mi documentación cargada (**{len(nombres_archivos)} archivo(s)**: {lista_archivos_txt}). "
            "¿Qué consulta específica sobre este material quieres realizar?"
        )
        return msg, [
            f"¿Qué temas principales abordan los documentos de {especialidad}?",
            f"Resumen clave de las guías cargadas en {nombre_chat}",
        ]

    if not ideas_rag:
        msg = (
            f"Revisé la documentación cargada en **{nombre_chat}** ({lista_archivos_txt}), "
            "pero no encontré fragmentos legibles que coincidan con esa consulta. "
            f"¿Podrías reformular tu pregunta usando términos propios de **{especialidad}**?"
        )
        return msg, [f"¿Qué temas cubren los documentos de {especialidad}?"]

    # Si este chat tiene un modelo ML CSV propio entrenado, podemos guiar paso a paso edad y tiempo
    if tiene_ml and not ctx["rangoEdad"] and num_turnos_usuario <= 2:
        msg = (
            f"Según la documentación de **{nombre_chat}**:\n• {ideas_rag[0]}\n\n"
            "Para calcular también el nivel de prioridad con el modelo entrenado de este asistente, **¿qué rango de edad corresponde al caso?**"
        )
        return msg, ["0-2 años", "3-5 años", "6-12 años", "13-17 años", "18-59 años", "60+ años"]

    if tiene_ml and not ctx["tiempoEvolucion"] and num_turnos_usuario <= 3:
        extra = f"\n• {ideas_rag[1]}" if len(ideas_rag) > 1 else ""
        msg = (
            f"Entendido ({ctx['rangoEdad']}). En las guías propias de **{nombre_chat}** también se destaca:{extra or (' ' + ideas_rag[0])}\n\n"
            "Para completar el triaje del modelo ML, **¿cuál es el tiempo aproximado de evolución?**"
        )
        return msg, ["Menos de 1 mes", "1 a 6 meses", "Más de 6 meses"]

    puntos = "\n".join(f"• {idea}" for idea in ideas_rag[:3])
    encabezado = f"Con base en la documentación cargada en **{nombre_chat}** (**{especialidad}**)"
    if prioridad_ml:
        encabezado += f" · Triaje ML: **{prioridad_ml}**"

    msg = (
        f"{encabezado}:\n\n"
        f"{puntos}\n\n"
        "¿Deseas consultar otro apartado específico de esta documentación?"
    )
    return msg, [
        f"Ver más puntos de los documentos de {especialidad}",
        "Hacer otra consulta sobre este material",
    ]


# ---------------------------------------------------------------------------
# Endpoints HTTP Internos
# ---------------------------------------------------------------------------

@app.get("/salud")
def salud() -> Dict[str, Any]:
    return {
        "estado": "OPERATIVO",
        "servicio": "fundacion-ai-service",
        "version": "2.1.0",
        "modoAislamientoRag": "ESTRICTO_POR_CHAT_ID",
        "geminiEnvConfigurado": bool(ENV_GEMINI_API_KEY),
    }


@app.post("/internal/rag/indexar")
def indexar_documento(req: IndexarSolicitud) -> Dict[str, Any]:
    ruta = Path(req.rutaArchivo)
    if not ruta.exists():
        raise HTTPException(status_code=404, detail="Archivo fisico no encontrado en volumen compartido")

    try:
        texto = extraer_texto_archivo(ruta, req.formato)
        fragmentos = fragmentar_texto(texto)
        if not fragmentos:
            with psycopg.connect(DATABASE_URL) as conn:
                conn.execute(
                    "UPDATE ai_documentos SET estado_indexacion = 'ERROR', "
                    "detalle_error = %s WHERE id = %s",
                    ("No se pudo extraer texto legible del archivo", req.documentoId),
                )
                conn.commit()
            raise HTTPException(
                status_code=422,
                detail="No se pudo extraer texto del archivo; verifique que no este protegido o danado",
            )

        info_ml = None
        if req.formato.upper() == "CSV":
            info_ml = entrenar_si_es_csv_estructurado(req.chatIaId, ruta)

        with psycopg.connect(DATABASE_URL) as conn:
            conn.execute("DELETE FROM ai_fragmentos_documento WHERE documento_id = %s", (req.documentoId,))
            for frag in fragmentos:
                vec_str = vector_a_literal_pg(frag)
                conn.execute(
                    "INSERT INTO ai_fragmentos_documento (chat_ia_id, documento_id, contenido, embedding) "
                    "VALUES (%s, %s, %s, %s::vector)",
                    (req.chatIaId, req.documentoId, frag, vec_str),
                )
            conn.execute(
                "UPDATE ai_documentos SET estado_indexacion = 'INDEXED', "
                "fragmentos_generados = %s, detalle_error = NULL WHERE id = %s",
                (len(fragmentos), req.documentoId),
            )
            conn.commit()

        return {
            "estado": "INDEXED",
            "fragmentos": len(fragmentos),
            "modeloMlActualizado": info_ml is not None,
            "metricasMl": info_ml,
        }
    except HTTPException:
        raise
    except Exception as ex:
        with psycopg.connect(DATABASE_URL) as conn:
            conn.execute(
                "UPDATE ai_documentos SET estado_indexacion = 'ERROR', detalle_error = %s WHERE id = %s",
                (str(ex)[:450], req.documentoId),
            )
            conn.commit()
        raise HTTPException(status_code=500, detail=f"Error al indexar documento: {ex}")


@app.post("/internal/rag/conversar")
def conversar_rag_y_ml(req: ConversarSolicitud) -> Dict[str, Any]:
    mensajes_usuario = [m.contenido.strip() for m in req.mensajes if m.rol == "user" and m.contenido.strip()]
    if not mensajes_usuario:
        raise HTTPException(status_code=400, detail="Envie al menos un mensaje del usuario")

    # REGLA #1 INQUEBRANTABLE: Si este chat_ia_id NO tiene documentos indexados, NO responde ni inventa informacion.
    docs_cargados, nombres_archivos, tiene_csv_indexado, total_fragmentos = obtener_estado_documental_chat(req.chatIaId)
    if docs_cargados == 0 or total_fragmentos == 0:
        mensaje_sin_docs = (
            f"Este asistente (**{req.nombreChat}** · **{req.especialidad}**) aún no tiene documentos cargados "
            "en su base de conocimiento RAG (**0 documentos indexados**).\n\n"
            "Cada asistente responde **únicamente** con su propia documentación verificada. "
            "Por favor carga al menos un archivo **PDF, DOCX, TXT o CSV** en **Superadmin → 6. Chats IA & RAG** para habilitar sus respuestas."
        )
        return {
            "respuesta": mensaje_sin_docs,
            "nivelPrioridad": None,
            "areaDetectada": None,
            "rangoEdadDetectado": None,
            "tiempoDetectado": None,
            "fragmentosConsultados": 0,
            "fuentesResumen": [],
            "sugerencias": [],
            "motorConversacional": "SIN_DOCUMENTOS_RAG",
            "disclaimer": req.disclaimer,
        }

    ultimo_msg = mensajes_usuario[-1]
    ctx = analizar_contexto_conversacion(mensajes_usuario, req.especialidad)

    # 2. Recuperar fragmentos EXCLUSIVAMENTE de req.chatIaId
    consulta_expandida = f"{ultimo_msg} {ctx['sintomasTexto'][:280]}"
    ideas_limpias, fuentes_citadas, max_sim_usr = buscar_evidencias_rag(
        req.chatIaId, ultimo_msg, consulta_expandida, limite=5
    )

    # 3. Verificar que la consulta realmente guarde relacion con los documentos de ESTE asistente
    palabras_a_validar = ctx["palabrasUltimo"] if ctx["palabrasUltimo"] else ctx["palabrasHistorial"]
    es_relevante = verificar_relevancia_en_corpus_chat(req.chatIaId, palabras_a_validar, max_sim_usr)

    if not ctx["esSaludoPuro"] and palabras_a_validar and not es_relevante:
        lista_archivos = ", ".join(nombres_archivos[:3])
        msg_fuera_dominio = (
            f"Revisé la documentación cargada en **{req.nombreChat}** ({lista_archivos}), "
            "pero **no encontré información relacionada con esa consulta**.\n\n"
            f"Este asistente responde únicamente sobre los contenidos incluidos en sus propios documentos de **{req.especialidad}**."
        )
        return {
            "respuesta": msg_fuera_dominio,
            "nivelPrioridad": None,
            "areaDetectada": None,
            "rangoEdadDetectado": None,
            "tiempoDetectado": None,
            "fragmentosConsultados": 0,
            "fuentesResumen": [],
            "sugerencias": [f"¿Qué temas cubren los documentos de {req.especialidad}?"],
            "motorConversacional": "FUERA_DE_DOCUMENTACION_RAG",
            "disclaimer": req.disclaimer,
        }

    # 4. Ejecutar Machine Learning SOLO si este chat especifico tiene un CSV entrenado activo
    tiene_ml = tiene_modelo_ml_activo(req.chatIaId, tiene_csv_indexado)
    prioridad_ml: Optional[str] = None
    if tiene_ml and ctx["tieneConsulta"] and (ctx["rangoEdad"] or ctx["tiempoEvolucion"] or len(mensajes_usuario) >= 2):
        prioridad_ml = predecir_prioridad_desde_campos(
            req.chatIaId,
            ctx["rangoEdad"] or "3-5 años",
            req.especialidad,
            ctx["tiempoEvolucion"] or "1 a 6 meses",
            ctx["sintomasTexto"],
        )

    # 5. Modo Hibrido (Gemini acotado estrictamente a fuentes_citadas o motor RAG local puro)
    api_key = (req.geminiApiKey or "").strip() or ENV_GEMINI_API_KEY
    modelo_gemini = (req.geminiModel or "").strip() or ENV_GEMINI_MODEL

    texto_llm = llamar_gemini_api(
        api_key=api_key,
        modelo_nombre=modelo_gemini,
        especialidad=req.especialidad,
        nombre_chat=req.nombreChat,
        descripcion_chat=req.descripcionChat,
        mensajes=req.mensajes,
        ctx=ctx,
        prioridad_ml=prioridad_ml,
        fuentes_rag=fuentes_citadas,
        nombres_archivos=nombres_archivos,
    )

    if texto_llm:
        respuesta_final = texto_llm
        motor_usado = f"GEMINI_RAG ({modelo_gemini})"
        sugerencias = [
            f"Profundizar más según los documentos de {req.especialidad}",
            "Hacer otra consulta sobre este material",
        ]
    else:
        respuesta_final, sugerencias = generar_respuesta_rag_estricta_local(
            nombre_chat=req.nombreChat,
            especialidad=req.especialidad,
            descripcion_chat=req.descripcionChat,
            num_turnos_usuario=len(mensajes_usuario),
            ctx=ctx,
            tiene_ml=tiene_ml,
            prioridad_ml=prioridad_ml,
            ideas_rag=ideas_limpias,
            nombres_archivos=nombres_archivos,
        )
        motor_usado = "MOTOR_RAG_LOCAL_ESTRICTO"

    return {
        "respuesta": respuesta_final,
        "nivelPrioridad": prioridad_ml,
        "areaDetectada": req.especialidad if ctx["tieneConsulta"] else None,
        "rangoEdadDetectado": ctx["rangoEdad"] if tiene_ml else None,
        "tiempoDetectado": ctx["tiempoEvolucion"] if tiene_ml else None,
        "fragmentosConsultados": 0 if ctx["esSaludoPuro"] else len(fuentes_citadas[:3]),
        "fuentesResumen": [] if ctx["esSaludoPuro"] else fuentes_citadas[:3],
        "sugerencias": sugerencias,
        "motorConversacional": motor_usado,
        "disclaimer": req.disclaimer,
    }


@app.post("/internal/rag/consultar")
def consultar_rag_y_ml(req: ConsultaSolicitud) -> Dict[str, Any]:
    docs_cargados, nombres_archivos, tiene_csv_indexado, total_fragmentos = obtener_estado_documental_chat(req.chatIaId)
    if docs_cargados == 0 or total_fragmentos == 0:
        return {
            "nivelPrioridad": "SIN_DOCUMENTOS_RAG",
            "fragmentosConsultados": 0,
            "orientacion": (
                f"Este asistente ({req.especialidad}) aún no tiene documentos cargados en su base de conocimiento RAG "
                "(0 documentos indexados). Cargue archivos PDF, DOCX, TXT o CSV en el panel de Superusuario."
            ),
            "disclaimer": req.disclaimer,
        }

    consulta_usuario = f"{req.areaConsulta} {req.sintomas} {req.preguntaAdicional or ''}".strip()
    consulta_expandida = f"{req.especialidad} {req.rangoEdad} {consulta_usuario}"
    ideas_limpias, fuentes_citadas, max_sim_usr = buscar_evidencias_rag(
        req.chatIaId, consulta_usuario, consulta_expandida, limite=3
    )

    palabras = extraer_palabras_tematicas(consulta_usuario)
    if palabras and not verificar_relevancia_en_corpus_chat(req.chatIaId, palabras, max_sim_usr):
        return {
            "nivelPrioridad": "FUERA_DE_DOCUMENTACION_RAG",
            "fragmentosConsultados": 0,
            "orientacion": (
                f"La consulta no se encuentra cubierta en los documentos cargados de este asistente "
                f"({', '.join(nombres_archivos[:3])})."
            ),
            "disclaimer": req.disclaimer,
        }

    tiene_ml = tiene_modelo_ml_activo(req.chatIaId, tiene_csv_indexado)
    prioridad = (
        predecir_prioridad_desde_campos(
            req.chatIaId, req.rangoEdad, req.areaConsulta, req.tiempoEvolucion, req.sintomas
        )
        if tiene_ml
        else "Orientación documental basada en guías cargadas"
    ) or "Orientación documental basada en guías cargadas"

    base_doc = "\n• " + "\n• ".join(fuentes_citadas[:3]) if fuentes_citadas else "\n• Sin coincidencias exactas."
    respuesta = (
        f"Orientación documental ({req.especialidad} · {req.areaConsulta}): {prioridad}.\n\n"
        f"Evidencia recuperada de los documentos propios de este asistente:{base_doc}"
    )

    return {
        "nivelPrioridad": prioridad,
        "fragmentosConsultados": len(fuentes_citadas[:3]),
        "orientacion": respuesta,
        "disclaimer": req.disclaimer,
    }
