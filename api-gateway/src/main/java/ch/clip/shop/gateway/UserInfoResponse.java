package ch.clip.shop.gateway;

import java.util.List;

/** Wer gerade angemeldet ist. */
public record UserInfoResponse(String username, List<String> roles) {
}
