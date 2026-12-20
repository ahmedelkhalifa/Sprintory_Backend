package team.sprintory_backend.audit;

/**
 * How a change was made, when not by hand (docs/ai-docs.md §14.7). Stored on task history and audit
 * entries. Their two writers read {@link #current()}, so the services in between pass nothing.
 */
public enum ChangeSource {

    /** The user applied one of the assistant's proposals. */
    ASSISTANT;

    private static final ThreadLocal<ChangeSource> CURRENT = new ThreadLocal<>();

    /** The source of the change running on this thread; null for a normal change. */
    public static ChangeSource current() {
        return CURRENT.get();
    }

    /** Runs {@code change} with this source. Always cleared afterwards: request threads are reused. */
    public void during(Runnable change) {
        CURRENT.set(this);
        try {
            change.run();
        } finally {
            CURRENT.remove();
        }
    }
}
