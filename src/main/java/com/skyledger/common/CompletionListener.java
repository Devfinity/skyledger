package com.skyledger.common;

/**
 * Receives a notification when a goal is completed. Lists and sidequests only know this interface,
 * so they never depend on the history module. The implementation must be quick and must not block,
 * because it is called on the Minecraft client thread.
 */
@FunctionalInterface
public interface CompletionListener {

	/** Called once per completed goal. If this throws, the goal stays active. */
	void onGoalCompleted(GoalSnapshot snapshot);
}
