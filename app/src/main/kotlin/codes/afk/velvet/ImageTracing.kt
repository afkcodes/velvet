package codes.afk.velvet

import codes.afk.velvet.core.common.Tracer
import codes.afk.velvet.core.common.Tracing
import coil3.EventListener
import coil3.decode.DecodeResult
import coil3.decode.Decoder
import coil3.fetch.FetchResult
import coil3.fetch.Fetcher
import coil3.request.ErrorResult
import coil3.request.ImageRequest
import coil3.request.Options
import coil3.request.SuccessResult

private const val REQUEST = "image.request"
private const val FETCH = "image.fetch"
private const val DECODE = "image.decode"

/**
 * The image loader's requests in the system trace (ENGINEERING_STANDARDS.md, "Tracing on a device"): `image.request`
 * from a request's start to its end, and within it `image.fetch` (the disk cache or the network) and `image.decode`.
 * Async sections, as a request's steps go from thread to thread. Velvet's transformations name their own bakes
 * (`art.room.bake`, `art.cardLogo.bake`, `art.logo.trim`). A request made while no trace is recorded gets no listener
 * at all; a label never names the picture.
 */
internal object ImageTracing : EventListener.Factory {
    override fun create(request: ImageRequest): EventListener {
        val tracer = Tracing.current
        return if (tracer.isEnabled) RequestSections(tracer, Tracing.nextCookie()) else EventListener.NONE
    }
}

/**
 * One request's sections, all with its [cookie]. The loader tells a request's events one after another, so what is open
 * needs no lock; a request that fails or is cancelled closes what it left open.
 */
private class RequestSections(private val tracer: Tracer, private val cookie: Int) : EventListener() {
    private val open = ArrayList<String>(OPEN_AT_MOST)

    override fun onStart(request: ImageRequest) = begin(REQUEST)

    override fun fetchStart(request: ImageRequest, fetcher: Fetcher, options: Options) = begin(FETCH)

    override fun fetchEnd(request: ImageRequest, fetcher: Fetcher, options: Options, result: FetchResult?) = end(FETCH)

    override fun decodeStart(request: ImageRequest, decoder: Decoder, options: Options) = begin(DECODE)

    override fun decodeEnd(request: ImageRequest, decoder: Decoder, options: Options, result: DecodeResult?) =
        end(DECODE)

    override fun onSuccess(request: ImageRequest, result: SuccessResult) = endAll()

    override fun onError(request: ImageRequest, result: ErrorResult) = endAll()

    override fun onCancel(request: ImageRequest) = endAll()

    private fun begin(label: String) {
        open += label
        tracer.beginAsyncSection(label, cookie)
    }

    private fun end(label: String) {
        if (open.remove(label)) tracer.endAsyncSection(label, cookie)
    }

    private fun endAll() {
        open.asReversed().forEach { tracer.endAsyncSection(it, cookie) }
        open.clear()
    }

    private companion object {
        /** The request, and the step under way within it. */
        const val OPEN_AT_MOST = 2
    }
}
