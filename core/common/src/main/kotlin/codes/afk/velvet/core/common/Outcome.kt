package codes.afk.velvet.core.common

/** The result of an operation that can fail in an expected way. Repositories return it; they never throw. */
public sealed interface Outcome<out T> {
    public data class Success<out T>(val value: T) : Outcome<T>

    public data class Failure(val error: DomainError) : Outcome<Nothing>
}

/** Transforms the value of a [Outcome.Success]; a [Outcome.Failure] passes through unchanged. */
public inline fun <T, R> Outcome<T>.map(transform: (T) -> R): Outcome<R> =
    when (this) {
        is Outcome.Success -> Outcome.Success(transform(value))
        is Outcome.Failure -> this
    }
