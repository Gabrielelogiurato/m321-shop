package ch.clip.shop.gateway;

import java.util.List;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.ProviderManager;
import org.springframework.security.authentication.dao.DaoAuthenticationProvider;
import org.springframework.security.core.userdetails.User;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.provisioning.InMemoryUserDetailsManager;

/**
 * Baut aus den konfigurierten Benutzern das, was Spring Security braucht:
 * eine Liste von Benutzern und einen Prüfer für Benutzername und Passwort.
 */
@Configuration
public class UserConfig {

    @Bean
    public PasswordEncoder passwordEncoder() {
        // BCrypt ist absichtlich langsam. Das stört bei einer Anmeldung
        // nicht, macht aber das Durchprobieren vieler Passwörter teuer.
        return new BCryptPasswordEncoder();
    }

    @Bean
    public UserDetailsService userDetailsService(ShopUserProperties einstellungen) {
        List<UserDetails> benutzer = einstellungen.users().stream()
                .map(person -> (UserDetails) User.withUsername(person.username())
                        .password(person.passwordHash())
                        .roles(person.roles().toArray(String[]::new))
                        .build())
                .toList();
        return new InMemoryUserDetailsManager(benutzer);
    }

    @Bean
    public AuthenticationManager authenticationManager(UserDetailsService benutzer,
                                                       PasswordEncoder kodierer) {
        DaoAuthenticationProvider pruefer = new DaoAuthenticationProvider(benutzer);
        pruefer.setPasswordEncoder(kodierer);
        return new ProviderManager(pruefer);
    }

    @Bean
    public JwtService jwtService(JwtProperties einstellungen) {
        return new JwtService(einstellungen, java.time.Clock.systemUTC());
    }
}
