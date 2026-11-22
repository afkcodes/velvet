package codes.afk.velvet.core.common

import javax.inject.Qualifier

/** The dispatcher for blocking work: disk and network. Never hard-code `Dispatchers.IO` in a class; inject this. */
@Qualifier @Retention(AnnotationRetention.RUNTIME) public annotation class IoDispatcher

/** The dispatcher for CPU-bound work: parsing, sorting, merging. Inject it instead of `Dispatchers.Default`. */
@Qualifier @Retention(AnnotationRetention.RUNTIME) public annotation class DefaultDispatcher
