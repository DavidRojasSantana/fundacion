/** Utilidades SEO: slugs amigables, metadatos dinamicos, Open Graph y JSON-LD Schema.org. */

export function generarSlugCurso(id: number, titulo: string): string {
  const base = (titulo || 'curso')
    .normalize('NFD')
    .replace(/[\u0300-\u036f]/g, '')
    .toLowerCase()
    .replace(/[^a-z0-9]+/g, '-')
    .replace(/(^-|-$)/g, '');
  return base ? `${id}-${base}` : String(id);
}

export function extraerIdDeSlug(slugId: string | undefined): number {
  if (!slugId) return Number.NaN;
  const match = slugId.match(/^(\d+)/);
  return match ? Number(match[1]) : Number.NaN;
}

function setMeta(selector: string, attrName: 'name' | 'property', attrVal: string, content: string) {
  let el = document.head.querySelector<HTMLMetaElement>(selector);
  if (!el) {
    el = document.createElement('meta');
    el.setAttribute(attrName, attrVal);
    document.head.appendChild(el);
  }
  el.setAttribute('content', content);
}

function setCanonical(url: string) {
  let link = document.head.querySelector<HTMLLinkElement>('link[rel="canonical"]');
  if (!link) {
    link = document.createElement('link');
    link.setAttribute('rel', 'canonical');
    document.head.appendChild(link);
  }
  link.setAttribute('href', url);
}

export interface OpcionesSeoPagina {
  titulo: string;
  descripcion: string;
  palabrasClave?: string;
  urlCanonica?: string;
  imagenOg?: string | null;
  robots?: string;
  googleVerification?: string;
  jsonLd?: Record<string, unknown> | null;
}

export function aplicarSeoPagina(opts: OpcionesSeoPagina) {
  document.title = opts.titulo;
  setMeta('meta[name="description"]', 'name', 'description', opts.descripcion);
  if (opts.palabrasClave) {
    setMeta('meta[name="keywords"]', 'name', 'keywords', opts.palabrasClave);
  }
  setMeta('meta[name="robots"]', 'name', 'robots', opts.robots || 'index, follow');

  const url = opts.urlCanonica || window.location.href.split('#')[0];
  setCanonical(url);

  // Open Graph (WhatsApp, Facebook, LinkedIn) & Twitter Card
  setMeta('meta[property="og:title"]', 'property', 'og:title', opts.titulo);
  setMeta('meta[property="og:description"]', 'property', 'og:description', opts.descripcion);
  setMeta('meta[property="og:url"]', 'property', 'og:url', url);
  setMeta('meta[name="twitter:title"]', 'name', 'twitter:title', opts.titulo);
  setMeta('meta[name="twitter:description"]', 'name', 'twitter:description', opts.descripcion);

  if (opts.imagenOg) {
    const absImg = opts.imagenOg.startsWith('http') ? opts.imagenOg : `${window.location.origin}${opts.imagenOg}`;
    setMeta('meta[property="og:image"]', 'property', 'og:image', absImg);
    setMeta('meta[name="twitter:image"]', 'name', 'twitter:image', absImg);
  }

  if (opts.googleVerification && opts.googleVerification.trim()) {
    setMeta(
      'meta[name="google-site-verification"]',
      'name',
      'google-site-verification',
      opts.googleVerification.trim()
    );
  }

  const scriptId = 'fundacion-json-ld';
  const previo = document.getElementById(scriptId);
  if (opts.jsonLd) {
    const script = (previo as HTMLScriptElement | null) || document.createElement('script');
    script.id = scriptId;
    script.type = 'application/ld+json';
    script.textContent = JSON.stringify(opts.jsonLd);
    if (!previo) document.head.appendChild(script);
  } else if (previo) {
    previo.remove();
  }
}
