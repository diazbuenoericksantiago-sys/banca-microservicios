package com.banca.cliente.domain.model;

/** Enmascaramiento de valores sensibles para que nunca lleguen en claro a logs o trazas. */
final class Mascara {

    private Mascara() {}

    /**
     * Deja visibles los ultimos caracteres.
     *
     * @param valor valor original
     * @param visibles cantidad de caracteres visibles al final
     * @return valor enmascarado
     */
    static String ultimos(String valor, int visibles) {
        if (valor == null) {
            return null;
        }
        int ocultos = Math.max(0, valor.length() - visibles);
        return "*".repeat(ocultos) + valor.substring(ocultos);
    }
}
