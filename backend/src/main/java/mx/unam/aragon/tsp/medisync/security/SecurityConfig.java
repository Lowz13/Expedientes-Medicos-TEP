package mx.unam.aragon.tsp.medisync.security;

import java.util.List;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.CorsConfigurationSource;
import org.springframework.web.cors.UrlBasedCorsConfigurationSource;

import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.DispatcherType;

@Configuration
@EnableWebSecurity
@EnableMethodSecurity(prePostEnabled = true)
public class SecurityConfig {

    private final JwtAuthenticationFilter jwtAuthenticationFilter;

    // Direcciones del frontend permitidas (variable CORS_ALLOWED_ORIGINS)
    @Value("${app.cors.allowed-origins}")
    private String[] allowedOrigins;

    public SecurityConfig(JwtAuthenticationFilter jwtAuthenticationFilter) {
        this.jwtAuthenticationFilter = jwtAuthenticationFilter;
    }

    @Bean
    public SecurityFilterChain securityFilterChain(HttpSecurity http) throws Exception {
        http
            .cors(cors -> cors.configurationSource(corsConfigurationSource()))
            .csrf(csrf -> csrf.disable())
            .sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
            .exceptionHandling(ex -> ex
                .authenticationEntryPoint((request, response, authException) -> {
                    response.setStatus(HttpServletResponse.SC_UNAUTHORIZED);
                    response.setContentType(MediaType.APPLICATION_JSON_VALUE);
                    response.getWriter().write("{\"error\":\"No autenticado o token inválido\",\"status\":401}");
                })
                .accessDeniedHandler((request, response, accessDeniedException) -> {
                    response.setStatus(HttpServletResponse.SC_FORBIDDEN);
                    response.setContentType(MediaType.APPLICATION_JSON_VALUE);
                    response.getWriter().write("{\"error\":\"Acceso denegado: no cuentas con los permisos necesarios\",\"status\":403}");
                })
            )
            .authorizeHttpRequests(auth -> auth
                .dispatcherTypeMatchers(DispatcherType.ERROR).permitAll()
                // Autenticación y documentación Swagger públicas
                .requestMatchers(
                    "/api/auth/**",
                    "/v3/api-docs/**",
                    "/swagger-ui/**",
                    "/swagger-ui.html",
                    "/webjars/**"
                ).permitAll()

                // Usuarios: exclusivo ADMIN
                .requestMatchers(HttpMethod.DELETE, "/api/usuarios/**").denyAll()
                .requestMatchers("/api/usuarios/**").hasRole("ADMIN")

                // Prohibir la eliminación de médicos y pacientes
                .requestMatchers(HttpMethod.DELETE,"/api/medicos/**","/api/pacientes/**").denyAll()

                // Cambio de estado exclusivo de ADMIN
                .requestMatchers(HttpMethod.PATCH,"/api/medicos/**","/api/pacientes/**").hasRole("ADMIN")

                // Médicos: lectura ADMIN y RECEPCIONISTA; escritura exclusivo ADMIN
                .requestMatchers(HttpMethod.GET, "/api/medicos/**").hasAnyRole("ADMIN", "RECEPCIONISTA")
                .requestMatchers("/api/medicos/**").hasRole("ADMIN")

                // Pacientes: lectura todos los roles internos; escritura ADMIN y RECEPCIONISTA
                .requestMatchers(HttpMethod.GET, "/api/pacientes/*/datos-clinicos").hasAnyRole("ADMIN", "MEDICO")
                .requestMatchers(HttpMethod.GET, "/api/pacientes/**").hasAnyRole("ADMIN", "RECEPCIONISTA", "MEDICO")
                .requestMatchers("/api/pacientes/**").hasAnyRole("ADMIN", "RECEPCIONISTA")

                // Citas: lectura todos los roles internos; registro y cancelación ADMIN y RECEPCIONISTA
                .requestMatchers(HttpMethod.GET, "/api/citas/disponibilidad").hasAnyRole("ADMIN", "RECEPCIONISTA")
                .requestMatchers(HttpMethod.GET, "/api/citas/**").hasAnyRole("ADMIN", "RECEPCIONISTA", "MEDICO")
                .requestMatchers("/api/citas/**").hasAnyRole("ADMIN", "RECEPCIONISTA")

                // Consultas y reportes PDF: lectura ADMIN y MEDICO
                // Escritura exclusiva del MEDICO
                .requestMatchers(HttpMethod.GET, "/api/consultas/**").hasAnyRole("ADMIN", "MEDICO")
                .requestMatchers("/api/consultas/**").hasRole("MEDICO")

                // Archivos clínicos: ADMIN y MEDICO
                // Escitura de archivos clínicos:MEDICO
                .requestMatchers(HttpMethod.GET, "/api/archivos/**").hasAnyRole("ADMIN", "MEDICO")
                .requestMatchers("/api/archivos/**").hasRole("MEDICO")

                // Cualquier otra ruta de la API requiere sesión
                .requestMatchers("/api/**").authenticated()

                // Lo demás es la página de React (HTML, JS, CSS e imágenes): pública
                .anyRequest().permitAll()
            )
            .addFilterBefore(jwtAuthenticationFilter, UsernamePasswordAuthenticationFilter.class);

        return http.build();
    }

    @Bean
    public CorsConfigurationSource corsConfigurationSource() {
        CorsConfiguration config = new CorsConfiguration();
        config.setAllowedOrigins(List.of(allowedOrigins));
        config.setAllowedMethods(List.of("GET", "POST", "PUT", "PATCH", "DELETE", "OPTIONS"));
        config.setAllowedHeaders(List.of("Authorization", "Content-Type"));
        config.setAllowCredentials(true);

        UrlBasedCorsConfigurationSource source = new UrlBasedCorsConfigurationSource();
        source.registerCorsConfiguration("/**", config);
        return source;
    }
}