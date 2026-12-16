package com.celestialstaff.spell;

/**
 * Copia en el cliente de los datos del jugador local (hechizos aprendidos, maná, enfriamientos).
 * La rellena SyncSpellsPacket. Es Java plano (sin clases de cliente), así que es seguro en el servidor.
 */
public final class ClientSpellCache {

    public static int unlockedMask = Spell.CELESTIAL.bit();
    public static float mana = 100.0F;
    public static float maxMana = 100.0F;
    /** Tiempo de juego del cliente en el que termina el enfriamiento de cada hechizo. */
    public static final long[] COOLDOWN_END = new long[Spell.VALUES.length];

    private ClientSpellCache() {
    }

    public static boolean isUnlocked(Spell spell) {
        return (unlockedMask & spell.bit()) != 0;
    }

    public static int cooldownLeft(Spell spell, long gameTime) {
        return (int) Math.max(0L, COOLDOWN_END[spell.id()] - gameTime);
    }
}
