package ch.clip.shop.gateway;

import jakarta.servlet.DispatcherType;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.HttpStatusEntryPoint;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;

/**
 * Welche Pfade offen sind und welche ein gültiges Token brauchen.
 *
 * <p>Grundgedanke: Der Katalog darf ohne Anmeldung gelesen werden. Alles,
 * was zu einer Person gehört oder etwas verändert, braucht eine Anmeldung.
 * Was gar nicht aufgeführt ist, braucht ebenfalls eine — die letzte Regel
 * ist {@code anyRequest().authenticated()}, nicht {@code permitAll()}.</p>
 */
@Configuration
@EnableWebSecurity
public class SecurityConfig {

    @Bean
    public SecurityFilterChain filterChain(HttpSecurity http, JwtService jwt) throws Exception {
        JwtAuthenticationFilter jwtFilter = new JwtAuthenticationFilter(jwt);

        http
                // Die API ist zustandslos und benutzt kein Cookie. CSRF-Schutz
                // schützt gegen Angriffe, die ein Cookie ausnutzen — ohne
                // Cookie gibt es nichts auszunutzen. Der Schutz hängt allein
                // am Token im Authorization-Header.
                .csrf(AbstractHttpConfigurer::disable)
                .formLogin(AbstractHttpConfigurer::disable)
                .httpBasic(AbstractHttpConfigurer::disable)
                .sessionManagement(verwaltung ->
                        verwaltung.sessionCreationPolicy(SessionCreationPolicy.STATELESS))

                .authorizeHttpRequests(regeln -> regeln
                        // Weist die Kette eine Anfrage ab, leitet Tomcat intern
                        // auf /error weiter. Diese interne Weiterleitung darf
                        // nicht nochmals geprüft werden, sonst wird aus einem
                        // 403 ein 401.
                        .dispatcherTypeMatchers(DispatcherType.ERROR, DispatcherType.ASYNC)
                            .permitAll()

                        // Offen: anmelden und im Katalog stöbern
                        .requestMatchers(HttpMethod.POST, "/auth/login").permitAll()
                        .requestMatchers(HttpMethod.GET, "/products", "/products/*").permitAll()
                        .requestMatchers("/swagger-ui.html", "/swagger-ui/**",
                                "/v3/api-docs/**").permitAll()

                        // Katalog ändern darf nur die Rolle ADMIN
                        .requestMatchers("/products/**").hasRole("ADMIN")

                        // Warenkorb: nur der eigene, oder ADMIN
                        .requestMatchers("/carts/{userId}/**")
                            .access(new CartOwnerAuthorizationManager())

                        // Lagerbestand ändern darf nur die Rolle ADMIN.
                        // Lesen darf jede angemeldete Person.
                        .requestMatchers(HttpMethod.PUT, "/inventory/**").hasRole("ADMIN")

                        // Alles Übrige, etwa /orders und /auth/me, braucht ein Token
                        .anyRequest().authenticated())

                .exceptionHandling(behandlung -> behandlung
                        // Kein oder ungültiges Token: 401, «nicht angemeldet».
                        // Statt einer Weiterleitung auf ein Anmeldeformular,
                        // das es bei einer API nicht gibt.
                        .authenticationEntryPoint(new HttpStatusEntryPoint(HttpStatus.UNAUTHORIZED))
                        // Angemeldet, aber nicht berechtigt: 403.
                        .accessDeniedHandler((anfrage, antwort, fehler) ->
                                antwort.setStatus(HttpStatus.FORBIDDEN.value())))

                .addFilterBefore(jwtFilter, UsernamePasswordAuthenticationFilter.class);

        return http.build();
    }
}
