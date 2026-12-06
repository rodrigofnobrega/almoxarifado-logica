package almoxarifado.service;

import java.text.Normalizer;

/** Busca textual sem acento e sem diferenciar maiúsculas (porta do StringUtil.deaccent da API). */
final class Search {
    private Search() {
    }

    // Pode lançar: o String.jml do OpenJML não especifica replaceAll (está como FIXME).
    /*@ behavior
      @   ensures \result != null;
      @*/
    static /*@ pure @*/ String normalize(String text) {
        return Normalizer.normalize(text.toLowerCase(), Normalizer.Form.NFD).replaceAll("\\p{M}", "");
    }

    /** true se a query for vazia ou se todas as suas palavras aparecerem em text. */
    /*@ normal_behavior
      @   requires query == null || isBlank(query);
      @   ensures \result;
      @ also behavior
      @   requires query != null && !isBlank(query);
      @*/
    static /*@ pure @*/ boolean matchesAllTokens(String text, /*@ nullable @*/ String query) {
        if (query == null || isBlank(query)) {
            return true;
        }
        String normalizedText = normalize(text);
        for (String token : normalize(query).trim().split("\\s+")) {
            if (!normalizedText.contains(token)) {
                return false;
            }
        }
        return true;
    }

    // String.isBlank não tem especificação no OpenJML; sem ela o ESC trata a chamada como 'assignable \everything'.
    /*@ normal_behavior
      @   ensures true;
      @*/
    static /*@ spec_public pure @*/ boolean isBlank(String text) {
        //@ maintaining 0 <= i && i <= text.length();
        //@ decreasing text.length() - i;
        for (int i = 0; i < text.length(); i++) {
            if (!Character.isWhitespace(text.charAt(i))) {
                return false;
            }
        }
        return true;
    }
}
