package com.catastrophic.health;

/** What a player does against an episode. Client and server both play it, see crisis/Crisis. */
public enum Response {
    /** Hold and let go to stay on the line of the breath. */
    BREATHE,
    /** The same through a throat that swells. */
    GASP,
    /** Gather air, and let go when the way is open. */
    COUGH,
    /** Keep the mouth shut while the chest jerks, and rest the jaw in between. */
    HOLD,
    /** Swallow each wave as it arrives. */
    SWALLOW,
    /** Keep a sliding cloth on a wandering hole. */
    PRESS,
    /** Head at the right angle, hold, and change the cloth. */
    PINCH,
    /** Push the blood back up, on the beat. */
    RISE,
    /** Catch the real beats of a stumbling heart. */
    CATCH,
    /** One tap each time the ember glows. */
    BEAT,
    /** Pull exactly as hard as the knot does. */
    STRETCH,
    /** Quick turns, left and right. */
    RUB,
    /** Turn against a world that rolls over. */
    BALANCE,
    /** Bring the view back after every jerk, and stand still. */
    STILL,
    /** The same, with one side that pulls all the time. */
    LOPSIDED,
    /** Keep looking at a light that wanders. */
    FOCUS,
    /** Look at the one that is real. */
    TRUTH,
    /** Shut the eyes in time, and open them again. */
    DARK,
    /** Do the opposite. */
    MIRROR,
    /** Nothing but food helps. */
    EAT
}
