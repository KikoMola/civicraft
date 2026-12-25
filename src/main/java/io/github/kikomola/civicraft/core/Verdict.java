package io.github.kikomola.civicraft.core;

/**
 * Lo que contesta un pueblo cuando se le pregunta por un trato.
 *
 * @param deal    el trato del que se habla, que puede venir retocado si se le ha pedido que lo iguale
 * @param balance esmeraldas que le sobran, o las que le faltan si es negativo
 */
public record Verdict(Deal deal, Answer answer, int balance) {
    public enum Answer {
        /** Ya esta firmado. */
        SIGNED,
        YES,
        /** Con algo mas, si. */
        NO,
        /** Ni por todas las esmeraldas del mundo. */
        NEVER,
        /** Alguno de los dos no puede dar lo que pone. */
        IMPOSSIBLE,
        /** Lo lleva una persona: tendra que contestar ella. */
        PERSON
    }

    /** Lo que se le pide a quien recibe la propuesta. */
    public enum Request {
        /** Solo su opinion. */
        ASK,
        /** Que ponga o quite esmeraldas hasta que le parezca bien. */
        EVEN,
        /** Que lo firme. */
        SIGN
    }
}
