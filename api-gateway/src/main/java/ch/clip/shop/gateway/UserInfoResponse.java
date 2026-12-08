package ch.clip.shop.gateway;

import java.util.List;

/** Wer bin ich gerade? Nuetzlich fuer das Frontend und zum Pruefen des Tokens. */
public record UserInfoResponse(String username, List<String> roles) {
}
