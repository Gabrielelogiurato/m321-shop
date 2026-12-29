package ch.clip.shop.gateway;

import java.util.List;

/** Was nach erfolgreicher Anmeldung zurückkommt. */
public record LoginResponse(String token, String username, List<String> roles) {
}
