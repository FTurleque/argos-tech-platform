package io.argos.aigateway;

import java.util.UUID;

/**
 * Clé d'un résumé IA conservé : nature, élément et version du prompt. Un résumé est conservé au plus une fois par clé
 * (IAG-06, design D1).
 */
public record CleResume(NatureResume nature, UUID element, int versionPrompt) {
}
