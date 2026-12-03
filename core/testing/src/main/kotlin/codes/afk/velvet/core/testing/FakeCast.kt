package codes.afk.velvet.core.testing

import codes.afk.velvet.core.common.DomainError
import codes.afk.velvet.core.common.Outcome
import codes.afk.velvet.core.data.CastRepository
import codes.afk.velvet.core.data.TmdbKeyAnswer
import codes.afk.velvet.core.data.TmdbKeyRepository
import codes.afk.velvet.core.model.CastMember
import codes.afk.velvet.core.model.ContentType
import codes.afk.velvet.core.model.Person
import codes.afk.velvet.core.model.PersonTitle
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow

/** A made-up cast member. */
public fun castMember(id: Int, name: String = "Actor $id", character: String? = "Part $id"): CastMember =
    CastMember(id, name, character, photo = null)

/** A made-up film of a person's. */
public fun personTitle(id: Int, name: String = "Film $id", type: ContentType = ContentType.Movie): PersonTitle =
    PersonTitle(id, type, name, year = 2000 + id, poster = null)

/** A made-up person. */
public fun person(id: Int, name: String = "Actor $id", titles: List<PersonTitle> = emptyList()): Person =
    Person(id, name, biography = "$name was born somewhere.", photo = null, titles = titles)

/**
 * A [CastRepository] that answers what it was told to, and remembers what it was asked. Without an answer a title has
 * nobody in it, and a person or a title's id is not found. [hold] keeps every answer until [release].
 */
public class FakeCastRepository(hasKey: Boolean = true) : CastRepository {
    private val keyed = MutableStateFlow(hasKey)
    private var gate: CompletableDeferred<Unit>? = null

    /** The casts by title or video id. */
    public val casts: MutableMap<String, Outcome<List<CastMember>>> = mutableMapOf()

    /** The people by id. */
    public val people: MutableMap<Int, Outcome<Person>> = mutableMapOf()

    /** The IMDb ids of titles by TMDB's id. */
    public val titleIds: MutableMap<Int, Outcome<String>> = mutableMapOf()

    /** Everything asked, in order: "cast tt1", "video tt1:1:2", "person 7", "title 5". */
    public val asked: MutableList<String> = mutableListOf()

    override val available: Flow<Boolean> = keyed

    /** The viewer gave a token, or took it away. */
    public fun setKey(has: Boolean) {
        keyed.value = has
    }

    /** Every answer waits from now on, until [release]. */
    public fun hold() {
        gate = CompletableDeferred()
    }

    /** The answers held come. */
    public fun release() {
        gate?.complete(Unit)
        gate = null
    }

    override suspend fun cast(type: ContentType, titleId: String): Outcome<List<CastMember>> =
        answer("cast $titleId") { casts[titleId] ?: Outcome.Success(emptyList()) }

    override suspend fun videoCast(type: ContentType, videoId: String): Outcome<List<CastMember>> =
        answer("video $videoId") { casts[videoId] ?: Outcome.Success(emptyList()) }

    override suspend fun person(id: Int): Outcome<Person> =
        answer("person $id") { people[id] ?: Outcome.Failure(DomainError.NotFound) }

    override suspend fun titleId(title: PersonTitle): Outcome<String> =
        answer("title ${title.tmdbId}") { titleIds[title.tmdbId] ?: Outcome.Failure(DomainError.NotFound) }

    private suspend fun <T> answer(question: String, answer: () -> Outcome<T>): Outcome<T> {
        asked += question
        gate?.await()
        return answer()
    }
}

/** A [TmdbKeyRepository] that answers [answer] and, when that is Saved, has a key from then on. */
public class FakeTmdbKeyRepository(hasKey: Boolean = false) : TmdbKeyRepository {
    private val keyed = MutableStateFlow(hasKey)

    /** What became of the next token entered. */
    public var answer: TmdbKeyAnswer = TmdbKeyAnswer.Saved

    /** What [forget] answers. */
    public var forgets: Outcome<Unit> = Outcome.Success(Unit)

    /** What was entered, in order: made-up tokens only. */
    public val entered: MutableList<String> = mutableListOf()

    override val hasKey: Flow<Boolean> = keyed

    override suspend fun set(entered: String): TmdbKeyAnswer {
        this.entered += entered
        if (answer == TmdbKeyAnswer.Saved) keyed.value = true
        return answer
    }

    override suspend fun forget(): Outcome<Unit> {
        if (forgets is Outcome.Success) keyed.value = false
        return forgets
    }
}
