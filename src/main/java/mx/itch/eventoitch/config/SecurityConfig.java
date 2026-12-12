package mx.itch.eventoitch.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;

import mx.itch.eventoitch.security.AutenticacionUsuario;

/**
 * Reglas de acceso.
 * - Público (sin iniciar sesión): inicio, listado y detalle de eventos, archivos estáticos.
 * - Organizador y administrador: gestión de eventos, agenda, catálogos y usuarios invitados.
 * - Cualquier otra ruta requiere iniciar sesión; los módulos personales (mis inscripciones, QR, constancias,
 *   notificaciones) se agregan en las siguientes entregas.
 * CSRF permanece activo (Thymeleaf agrega el token en los formularios con th:action).
 */
@Configuration
@EnableWebSecurity
public class SecurityConfig {

    @Bean
    public PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }

    @Bean
    public SecurityFilterChain filterChain(HttpSecurity http, AutenticacionUsuario autenticacion) throws Exception {
        http
            .authenticationProvider(autenticacion)
            .authorizeHttpRequests(auth -> auth
                .requestMatchers("/css/**", "/js/**", "/img/**", "/uploads/**", "/favicon.ico", "/login", "/registro", "/error").permitAll()
                // formularios de eventos: solo organizador (deben ir antes de la regla pública de /eventos/{id})
                .requestMatchers("/eventos/nuevo", "/eventos/*/editar").hasRole("ORGANIZADOR")
                // inscripciones: el organizador inscribe y cancela; el estudiante se inscribe solo (lo valida el servicio)
                .requestMatchers("/inscripciones/nueva", "/inscripciones/guardar", "/inscripciones/*/cancelar", "/inscripciones/*/autorizar", "/inscripciones/*/rechazar",
                        "/inscripciones/*/qr/regenerar").hasRole("ORGANIZADOR")
                // asistencia: registrar y eliminar es del organizador; consultar depende del rol (lo valida el servicio)
                .requestMatchers("/asistencias/manual", "/asistencias/*/anular").hasRole("ORGANIZADOR")
                // constancias: emitirlas es del organizador; ver y descargar las propias, de cualquier rol
                .requestMatchers("/constancias/nueva", "/constancias/emitir", "/constancias/emitir-masiva",
                        "/constancias/*/eliminar").hasRole("ORGANIZADOR")
                // clima (alerta de riesgo) y reportes: organizador
                .requestMatchers("/clima/**", "/reportes/**").hasRole("ORGANIZADOR")
                .requestMatchers(HttpMethod.GET, "/", "/eventos", "/eventos/{id}").permitAll()
                .requestMatchers("/eventos/**", "/agenda/**", "/categorias/**", "/espacios/**", "/usuarios/**",
                        "/api/**").hasRole("ORGANIZADOR")
                .anyRequest().authenticated())
            // la vista previa de constancias carga el PDF en un iframe de la misma página
            .headers(h -> h.frameOptions(f -> f.sameOrigin()))
            .formLogin(form -> form
                .loginPage("/login")
                .defaultSuccessUrl("/", false)
                .failureUrl("/login?error")
                .permitAll())
            .logout(logout -> logout.logoutSuccessUrl("/?salio").permitAll());
        return http.build();
    }
}
