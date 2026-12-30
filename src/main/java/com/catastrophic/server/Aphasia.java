package com.catastrophic.server;

import net.minecraft.util.RandomSource;

/** Speech after damage to the language centres: right idea, wrong words. */
public final class Aphasia {
    private static final String[] WRONG_WORDS = {"the thing", "uh", "spoon", "tuesday", "no, not that", "blue", "door", "mm", "water", "what's it called"};

    private Aphasia() {}

    /** @param severity 0 to 100; at 100 nearly every word is affected. */
    public static String garble(String text, float severity, RandomSource random) {
        String[] words = text.split(" ");
        for (int i = 0; i < words.length; i++) {
            if (random.nextFloat() * 110 >= severity) continue;
            words[i] = words[i].length() < 4 || random.nextBoolean() ? WRONG_WORDS[random.nextInt(WRONG_WORDS.length)] : scramble(words[i], random);
        }
        return String.join(" ", words);
    }

    /** Shuffles the inner letters. */
    private static String scramble(String word, RandomSource random) {
        char[] letters = word.toCharArray();
        for (int i = letters.length - 2; i > 1; i--) {
            int other = 1 + random.nextInt(i);
            char swap = letters[i];
            letters[i] = letters[other];
            letters[other] = swap;
        }
        return new String(letters);
    }
}
