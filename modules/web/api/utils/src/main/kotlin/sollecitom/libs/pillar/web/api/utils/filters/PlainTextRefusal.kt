package sollecitom.libs.pillar.web.api.utils.filters

import org.http4k.core.ContentType
import org.http4k.core.Response
import org.http4k.core.Status
import sollecitom.libs.swissknife.http4k.utils.contentType

/**
 * A refusal with [status] whose [reason] is the plain-text body, which every protocol carries: HTTP/2 carries no reason phrase, and http4k refuses one with a line break, turning the refusal into a 500.
 * The reason is fixed text written by the caller, never what the request held or an exception's message, which can repeat it: those go to the log.
 */
fun Response.Companion.plainTextRefusal(status: Status, reason: String): Response = Response(status).contentType(ContentType.TEXT_PLAIN).body(reason)
