package co.glp1prices.app

import android.app.Application
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.core.net.toUri

class App : Application() {
    override fun onCreate() {
        super.onCreate()
        Reminders.createChannel(this)
    }
}

object Brand {
    const val PARTNER_LINE = "Some of the links are from our partners. We might earn a commission if you click one."
    const val EMAIL = "hello@glp1prices.co"
    val privacy: Uri = "https://glp1prices.co/legal/privacy".toUri()

    /** A page of glp1prices.co, marked as opened from this app. */
    fun page(path: String, place: String, vararg extra: Pair<String, String>): Uri = "https://glp1prices.co$path".toUri().buildUpon().apply {
        extra.forEach { (name, value) -> appendQueryParameter(name, value) }
        appendQueryParameter("utm_source", "android_app")
        appendQueryParameter("utm_medium", "app")
        appendQueryParameter("utm_campaign", place)
    }.build()

    /** The provider's prices for this medicine on glp1prices.co, this one first, at the strength the reader had open ("tablet|5.5 mg"). */
    fun page(offer: Offer, dose: String?): Uri =
        page("/from-app/${offer.medicine}", "offer", *listOfNotNull("provider" to offer.seller, "offer" to offer.id, dose?.let { "dose" to it }).toTypedArray())
}

/** Opens a page of the site in the reader's own browser. */
fun Context.browse(page: Uri) {
    try {
        startActivity(Intent(Intent.ACTION_VIEW, page))
    } catch (_: ActivityNotFoundException) {
        Toast.makeText(this, "No browser on this phone opens $page", Toast.LENGTH_LONG).show()
    }
}

/** Opens a mail to us in the reader's own mail app. */
fun Context.write() {
    try {
        startActivity(Intent(Intent.ACTION_SENDTO, "mailto:${Brand.EMAIL}".toUri()))
    } catch (_: ActivityNotFoundException) {
        Toast.makeText(this, "Write to us at ${Brand.EMAIL}", Toast.LENGTH_LONG).show()
    }
}
