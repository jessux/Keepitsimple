package com.keepitsimple

import android.app.Activity
import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.speech.RecognizerIntent
import android.widget.RemoteViews
import android.widget.Toast

/** Bouton micro sur l'écran d'accueil : dicter une tâche sans ouvrir KIS. */
class MicWidget : AppWidgetProvider() {
    override fun onUpdate(c: Context, manager: AppWidgetManager, ids: IntArray) {
        val dictate = PendingIntent.getActivity(
            c, 4, Intent(c, DictateActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        manager.updateAppWidget(ids, RemoteViews(c.packageName, R.layout.widget_mic).apply {
            setOnClickPendingIntent(R.id.widgetMic, dictate)
        })
    }
}

/** Écran invisible : seule la fenêtre de dictée d'Android apparaît, par-dessus l'écran d'accueil. */
class DictateActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (savedInstanceState != null) return // rotation : la dictée est déjà en cours
        if (!OnboardingActivity.done(this)) return openKis() // jamais lancée : présentation et autorisations d'abord
        if (!Pro.unlocked(this)) {
            MainActivity.pendingOffer = "Le widget fait partie de la version complète."
            return openKis()
        }
        try {
            startActivityForResult(
                Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH)
                    .putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                    .putExtra(RecognizerIntent.EXTRA_LANGUAGE, "fr-FR")
                    .putExtra(RecognizerIntent.EXTRA_PROMPT, "Quelle tâche ?"), 1
            )
        } catch (e: ActivityNotFoundException) {
            toast("Reconnaissance vocale indisponible")
            finish()
        }
    }

    @Deprecated("Deprecated in Java")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        val text = data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)?.firstOrNull()?.trim()
        if (resultCode != RESULT_OK || text.isNullOrEmpty()) return finish()
        if (VoiceCommand.matches(text)) {
            // « supprime la 3 », « lis mes tâches »… : demandent la liste ou la voix, KIS s'ouvre pour les exécuter
            MainActivity.pendingVoice = text
            return openKis()
        }
        val task = TaskActions.add(this, text, ::toast)
        toast("Ajouté n°${task.num} : ${MainActivity.label(task)}")
        finish()
    }

    /** Même intent que l'icône : ramène KIS au premier plan sans créer un deuxième écran. */
    private fun openKis() {
        startActivity(packageManager.getLaunchIntentForPackage(packageName))
        finish()
    }

    private fun toast(text: String) = Toast.makeText(applicationContext, text, Toast.LENGTH_LONG).show()
}
