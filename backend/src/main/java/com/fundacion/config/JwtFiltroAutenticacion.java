package com.fundacion.config;

import com.fundacion.logica.JwtServicio;
import com.fundacion.logica.UsuarioCtrl;
import com.fundacion.modelo.Usuario;
import io.jsonwebtoken.Claims;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.lang.NonNull;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.authentication.WebAuthenticationDetailsSource;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.util.List;
import java.util.Optional;

/**
 * Filtro stateless JWT que autentica cada peticion y verifica que la cuenta siga activa (RQ17).
 */
@Component
public class JwtFiltroAutenticacion extends OncePerRequestFilter {

    private static final String PREFIJO_BEARER = "Bearer ";

    private final JwtServicio jwtServicio;
    private final UsuarioCtrl usuarioCtrl;

    public JwtFiltroAutenticacion(JwtServicio jwtServicio, UsuarioCtrl usuarioCtrl) {
        this.jwtServicio = jwtServicio;
        this.usuarioCtrl = usuarioCtrl;
    }

    @Override
    protected void doFilterInternal(
            @NonNull HttpServletRequest request,
            @NonNull HttpServletResponse response,
            @NonNull FilterChain filterChain) throws ServletException, IOException {

        String cabecera = request.getHeader("Authorization");
        if (cabecera != null && cabecera.startsWith(PREFIJO_BEARER)
                && SecurityContextHolder.getContext().getAuthentication() == null) {

            String token = cabecera.substring(PREFIJO_BEARER.length()).trim();
            if (jwtServicio.esTokenValido(token)) {
                Claims claims = jwtServicio.extraerClaims(token);
                String correo = claims.getSubject();
                Optional<Usuario> usuarioOpt = usuarioCtrl.buscarActivoPorCorreo(correo);
                if (usuarioOpt.isPresent()) {
                    Usuario usuario = usuarioOpt.get();
                    var autoridad = new SimpleGrantedAuthority("ROLE_" + usuario.obtenerRol());
                    var auth = new UsernamePasswordAuthenticationToken(
                            usuario, null, List.of(autoridad)
                    );
                    auth.setDetails(new WebAuthenticationDetailsSource().buildDetails(request));
                    SecurityContextHolder.getContext().setAuthentication(auth);
                }
            }
        }
        filterChain.doFilter(request, response);
    }
}
