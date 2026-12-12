package com.example.playback

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

/**
 * BroadcastReceiver allowing external Gym / Workout apps, smartwatch bridges, Tasker, or MacroDroid
 * to send workout phase triggers directly to AURIX in the background without opening the UI.
 *
 * Action: `com.example.aurix.ACTION_GYM_COMMAND`
 * Extras:
 * - `cmd`: `"start_workout"`, `"start_set"`, `"start_rest"`, `"pr_drop"`, `"stop_workout"`
 * - `rest_sec`: `Int` (e.g., `90`)
 * - `profile`: `"heavy_lift"`, `"hypertrophy"`, `"hiit_cardio"`, `"recovery"`
 * - `partner_name`: `String` (e.g., `"My Gym App"`)
 */
class GymCommandReceiver : BroadcastReceiver() {
  override fun onReceive(context: Context?, intent: Intent?) {
    if (context == null || intent == null) return
    GymWorkoutController.handleExternalGymIntent(context.applicationContext, intent)
  }
}
