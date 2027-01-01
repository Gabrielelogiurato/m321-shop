package ch.clip.shop.gateway;

import java.util.List;

/** Was nach erfolgreicher Prüfung eines Tokens feststeht. */
public record GeprueftesToken(String benutzername, List<String> rollen) {
}
