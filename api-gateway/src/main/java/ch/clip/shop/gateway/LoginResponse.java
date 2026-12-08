package ch.clip.shop.gateway;

import java.util.List;

/**
 * Antwort auf eine erfolgreiche Anmeldung. Das Token gehoert bei allen
 * weiteren Aufrufen in die Kopfzeile "Authorization: Bearer ...".
 */
public record LoginResponse(String token, String tokenType, long expiresInSeconds,
                            String username, List<String> roles) {
}
