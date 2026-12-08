package mx.unam.aragon.tsp.medisync.security;

import java.io.IOException;
import java.util.List;
import java.util.Objects;

import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import io.jsonwebtoken.Claims;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import mx.unam.aragon.tsp.medisync.models.Usuario;
import mx.unam.aragon.tsp.medisync.repositories.UsuarioRepository;

@Component
public class JwtAuthenticationFilter extends OncePerRequestFilter {

    private final JwtUtil jwtUtil;
    private final UsuarioRepository usuarioRepository;

    public JwtAuthenticationFilter(JwtUtil jwtUtil, UsuarioRepository usuarioRepository) {
        this.jwtUtil = jwtUtil;
        this.usuarioRepository = usuarioRepository;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request,
                                    HttpServletResponse response,
                                    FilterChain filterChain) throws ServletException, IOException {

        String authHeader = request.getHeader("Authorization");

        if (authHeader != null && authHeader.startsWith("Bearer ")) {
            String token = authHeader.substring(7);

            if (jwtUtil.esTokenValido(token)) {
                Claims claims = jwtUtil.extraerClaims(token);
                String usuarioId = claims.getSubject();
                String versionSesion = claims.get("versionSesion", String.class);

                usuarioRepository.findById(usuarioId)
                        .filter(Usuario::isActivo)
                        .filter(usuario -> usuario.getRol() != null)
                        .filter(usuario -> Objects.equals(usuario.getVersionSesion(), versionSesion))
                        .ifPresent(usuario -> {
                            var authorities = List.of(new SimpleGrantedAuthority("ROLE_" + usuario.getRol().name()));
                            var autenticacion = new UsernamePasswordAuthenticationToken(usuarioId, null, authorities);
                            SecurityContextHolder.getContext().setAuthentication(autenticacion);
                        });
            }
        }

        filterChain.doFilter(request, response);
    }
}