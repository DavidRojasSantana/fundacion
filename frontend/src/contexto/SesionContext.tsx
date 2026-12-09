import { createContext, useContext, useEffect, useState, type ReactNode } from 'react';
import {
  apiCerrarSesion,
  apiIniciarSesion,
  apiObtenerPerfilActual,
  guardarToken,
  limpiarSesion,
  obtenerToken
} from '../servicios/apiCliente';
import type { RolUsuario, UsuarioSesion } from '../tipos/dominio';

interface ContextoSesionValor {
  usuario: UsuarioSesion | null;
  cargandoSesion: boolean;
  membresiaExpiradaRecien: boolean;
  iniciarSesionContexto: (correo: string, contrasena: string) => Promise<UsuarioSesion>;
  refrescarPerfilSesion: () => Promise<void>;
  cerrarSesionContexto: () => Promise<void>;
  limpiarAvisoExpiracion: () => void;
}

const SesionContext = createContext<ContextoSesionValor | undefined>(undefined);

export function ProveedorSesion({ children }: { children: ReactNode }) {
  const [usuario, setUsuario] = useState<UsuarioSesion | null>(null);
  const [cargandoSesion, setCargandoSesion] = useState<boolean>(true);
  const [membresiaExpiradaRecien, setMembresiaExpiradaRecien] = useState<boolean>(false);

  useEffect(() => {
    const token = obtenerToken();
    if (!token) {
      setCargandoSesion(false);
      return;
    }
    apiObtenerPerfilActual()
      .then((perfil) => setUsuario(perfil))
      .catch(() => {
        limpiarSesion();
        setUsuario(null);
      })
      .finally(() => setCargandoSesion(false));
  }, []);

  async function iniciarSesionContexto(correo: string, contrasena: string): Promise<UsuarioSesion> {
    const res = await apiIniciarSesion(correo, contrasena);
    guardarToken(res.token);
    setUsuario(res.usuario);
    setMembresiaExpiradaRecien(res.membresiaExpiradaRecien);
    return res.usuario;
  }

  async function refrescarPerfilSesion(): Promise<void> {
    if (!obtenerToken()) return;
    const actualizado = await apiObtenerPerfilActual();
    setUsuario(actualizado);
    if (actualizado.esPremium) {
      setMembresiaExpiradaRecien(false);
    }
  }

  async function cerrarSesionContexto(): Promise<void> {
    try {
      await apiCerrarSesion();
    } catch {
      // Limpieza local garantizada aunque no haya red
    } finally {
      limpiarSesion();
      setUsuario(null);
      setMembresiaExpiradaRecien(false);
    }
  }

  return (
    <SesionContext.Provider
      value={{
        usuario,
        cargandoSesion,
        membresiaExpiradaRecien,
        iniciarSesionContexto,
        refrescarPerfilSesion,
        cerrarSesionContexto,
        limpiarAvisoExpiracion: () => setMembresiaExpiradaRecien(false)
      }}
    >
      {children}
    </SesionContext.Provider>
  );
}

export function usarSesion(): ContextoSesionValor {
  const ctx = useContext(SesionContext);
  if (!ctx) {
    throw new Error('usarSesion debe utilizarse dentro de ProveedorSesion');
  }
  return ctx;
}

export function rutaInicialPorRol(rol: RolUsuario): string {
  switch (rol) {
    case 'SUPERADMIN':
      return '/superadmin/usuarios';
    case 'DOCENTE':
      return '/docente';
    default:
      return '/estudiante/bienvenida';
  }
}
