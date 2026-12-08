package ch.clip.shop.gateway;

import jakarta.servlet.DispatcherType;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.HttpStatusEntryPoint;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;
import org.springframework.http.HttpStatus;

/**
 * Welche Pfade am Gateway offen sind und welche ein gueltiges Token brauchen.
 *
 * <p>Grundgedanke: Der Katalog darf ohne Anmeldung gelesen werden, alles was
 * zu einer Person gehoert oder etwas veraendert nicht.</p>
 */
@Configuration
@EnableWebSecurity
public class SecurityConfig {

    @Bean
    public SecurityFilterChain filterChain(HttpSecurity http, JwtService jwtService)
            throws Exception {
        JwtAuthenticationFilter jwtFilter = new JwtAuthenticationFilter(jwtService);
        http
                // Die API ist zustandslos und benutzt kein Cookie, darum ist CSRF
                // hier nicht noetig. Der Schutz haengt allein am Token.
                .csrf(AbstractHttpConfigurer::disable)
                .formLogin(AbstractHttpConfigurer::disable)
                .httpBasic(AbstractHttpConfigurer::disable)
                .sessionManagement(verwaltung ->
                        verwaltung.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .authorizeHttpRequests(regeln -> regeln
                        // Weist die Kette eine Anfrage ab, leitet Tomcat intern auf /error
                        // weiter. Diese interne Weiterleitung darf nicht noch einmal
                        // geprueft werden, sonst wird aus einem 403 ein 401.
                        .dispatcherTypeMatchers(DispatcherType.ERROR, DispatcherType.ASYNC)
                            .permitAll()

                        // Offen: anmelden und im Katalog stoebern
                        .requestMatchers(HttpMethod.POST, "/auth/login").permitAll()
                        .requestMatchers(HttpMethod.GET, "/products", "/products/*").permitAll()
                        .requestMatchers("/actuator/health/**", "/actuator/info").permitAll()
                        .requestMatchers("/swagger-ui.html", "/swagger-ui/**", "/v3/api-docs/**")
                            .permitAll()

                        // Katalog aendern darf nur die Rolle ADMIN
                        .requestMatchers("/products/**").hasRole("ADMIN")

                        // Warenkorb: nur der eigene
                        .requestMatchers("/carts/{userId}/**")
                            .access(new CartOwnerAuthorizationManager())

                        // Lagerbestand aendern darf nur die Rolle ADMIN
                        .requestMatchers(HttpMethod.PUT, "/inventory/**").hasRole("ADMIN")

                        // Alles Uebrige, zum Beispiel /orders und /auth/me, braucht ein Token
                        .anyRequest().authenticated())
                // Ohne gueltiges Token gibt es 401 statt einer Weiterleitung auf ein Login-Formular.
                .exceptionHandling(behandlung -> behandlung
                        // Kein Token: 401. Token vorhanden, aber nicht berechtigt: 403.
                        .authenticationEntryPoint(new HttpStatusEntryPoint(HttpStatus.UNAUTHORIZED))
                        .accessDeniedHandler((anfrage, antwort, fehler) ->
                                antwort.setStatus(HttpStatus.FORBIDDEN.value())))
                .addFilterBefore(jwtFilter, UsernamePasswordAuthenticationFilter.class);

        return http.build();
    }

    @Bean
    public PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }
}
