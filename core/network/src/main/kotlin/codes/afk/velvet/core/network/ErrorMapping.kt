package codes.afk.velvet.core.network

import codes.afk.velvet.core.common.DomainError
import java.io.IOException
import java.io.InterruptedIOException
import java.net.HttpURLConnection.HTTP_FORBIDDEN
import java.net.HttpURLConnection.HTTP_NOT_FOUND
import java.net.HttpURLConnection.HTTP_UNAUTHORIZED

private val SUCCESS_STATUSES = 200..299

/** The one place transport failures become a [DomainError]. Timeouts are told apart from other broken connections. */
internal fun IOException.toDomainError(): DomainError =
    when (this) {
        is InterruptedIOException -> DomainError.Timeout // includes SocketTimeoutException and OkHttp's call timeout
        else -> DomainError.Network
    }

/** The one place HTTP statuses become a [DomainError]; null for a success status. */
internal fun httpFailure(status: Int): DomainError? =
    when (status) {
        in SUCCESS_STATUSES -> null
        HTTP_UNAUTHORIZED,
        HTTP_FORBIDDEN -> DomainError.Unauthorized
        HTTP_NOT_FOUND -> DomainError.NotFound
        else -> DomainError.Http(status)
    }
