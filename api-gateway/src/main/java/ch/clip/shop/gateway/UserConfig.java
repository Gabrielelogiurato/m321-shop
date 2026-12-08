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
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.provisioning.InMemoryUserDetailsManager;

/**
 * Die Benutzerliste des Shops.
 *
 * <p>Die Benutzer stehen in der application.yml, die Passwoerter nur als
 * BCrypt-Hash. Fuer einen echten Shop wuerde hier ein Kundenservice oder ein
 * Identity Provider stehen; die Schnittstelle {@link UserDetailsService} bliebe
 * dieselbe.</p>
 */
@Configuration
public class UserConfig {

    @Bean
    public UserDetailsService userDetailsService(ShopUserProperties einstellungen) {
        List<UserDetails> benutzer = einstellungen.users().stream()
                .map(eintrag -> (UserDetails) User.withUsername(eintrag.username())
                        .password(eintrag.passwordHash())
                        .roles(eintrag.roles().toArray(String[]::new))
                        .build())
                .toList();
        return new InMemoryUserDetailsManager(benutzer);
    }

    @Bean
    public AuthenticationManager authenticationManager(UserDetailsService userDetailsService,
                                                       PasswordEncoder passwordEncoder) {
        DaoAuthenticationProvider pruefer = new DaoAuthenticationProvider(userDetailsService);
        pruefer.setPasswordEncoder(passwordEncoder);
        return new ProviderManager(pruefer);
    }
}
