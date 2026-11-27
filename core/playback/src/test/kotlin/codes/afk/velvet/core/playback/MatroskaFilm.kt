package codes.afk.velvet.core.playback

import java.nio.ByteBuffer

/**
 * A Matroska film laid out as mkvmerge writes one: the seek head, info and one AC-3 track, then a cluster every
 * [CLUSTER_SECONDS] seconds, each with a frame every [FRAME_SECONDS] seconds, then the cues, last. Where each part sits
 * in the file is kept, so a test can say what was read of it.
 *
 * @property headerEnd where the header (seek head, info, tracks) ends and the first cluster starts.
 * @property clusters where each cluster starts and ends ([LongRange.last] exclusive), the first at 0 s.
 * @property cues where the cues start and end.
 */
internal class MatroskaFilm
private constructor(
    val bytes: ByteArray,
    val headerEnd: Long,
    val clusters: List<LongRange>,
    val cues: LongRange,
) {
    companion object {
        const val CLUSTER_SECONDS = 10
        private const val FRAME_SECONDS = 2
        private const val FRAMES_PER_CLUSTER = CLUSTER_SECONDS / FRAME_SECONDS
        private const val FRAME_BYTES = 2_048
        private const val MS_PER_SECOND = 1_000L

        private const val EBML = 0x1A45DFA3
        private const val DOC_TYPE = 0x4282
        private const val SEGMENT = 0x18538067
        private const val SEEK_HEAD = 0x114D9B74
        private const val SEEK = 0x4DBB
        private const val SEEK_ID = 0x53AB
        private const val SEEK_POSITION = 0x53AC
        private const val INFO = 0x1549A966
        private const val TIMECODE_SCALE = 0x2AD7B1
        private const val DURATION = 0x4489
        private const val TRACKS = 0x1654AE6B
        private const val CLUSTER = 0x1F43B675
        private const val TIME_CODE = 0xE7
        private const val SIMPLE_BLOCK = 0xA3
        private const val CUES = 0x1C53BB6B
        private const val CUE_POINT = 0xBB
        private const val CUE_TIME = 0xB3
        private const val CUE_TRACK_POSITIONS = 0xB7
        private const val CUE_TRACK = 0xF7
        private const val CUE_CLUSTER_POSITION = 0xF1
        private val CUES_ID = byteArrayOf(0x1C, 0x53, 0xBB.toByte(), 0x6B)

        /** A film [clusterCount] clusters long. */
        fun of(clusterCount: Int): MatroskaFilm {
            val durationMs = clusterCount * CLUSTER_SECONDS * MS_PER_SECOND
            val info =
                Ebml.element(INFO, Ebml.uint(TIMECODE_SCALE, 1_000_000), Ebml.float(DURATION, durationMs.toDouble()))
            val before = info + Ebml.element(TRACKS, MatroskaFiles.ac3)
            val clusters = (0 until clusterCount).map { cluster(it * CLUSTER_SECONDS * MS_PER_SECOND) }
            // Positions are counted from the start of the segment's content, as Matroska counts them.
            val firstCluster = seekHead(cuesAt = 0).size + before.size.toLong()
            val clusterStarts = clusters.runningFold(firstCluster) { at, cluster -> at + cluster.size }
            val cuesAt = clusterStarts.last()
            val cues =
                Ebml.element(
                    CUES,
                    *clusters.indices
                        .map { cuePoint(it * CLUSTER_SECONDS * MS_PER_SECOND, clusterStarts[it]) }
                        .toTypedArray(),
                )
            val header = Ebml.element(EBML, Ebml.string(DOC_TYPE, "matroska"))
            val segment = Ebml.element(SEGMENT, seekHead(cuesAt), before, *clusters.toTypedArray(), cues)
            val content = header.size + SEGMENT_HEAD
            return MatroskaFilm(
                bytes = header + segment,
                headerEnd = content + firstCluster,
                clusters = clusters.indices.map { (content + clusterStarts[it])..(content + clusterStarts[it + 1]) },
                cues = (content + cuesAt)..(content + cuesAt + cues.size),
            )
        }

        /** A segment's ID (four bytes) and its size (eight, as [Ebml] writes every size). */
        private const val SEGMENT_HEAD = 12L

        private fun cluster(atMs: Long): ByteArray =
            Ebml.element(
                CLUSTER,
                Ebml.uint(TIME_CODE, atMs),
                *(0 until FRAMES_PER_CLUSTER)
                    .map { frame -> block((frame * FRAME_SECONDS * MS_PER_SECOND).toInt()) }
                    .toTypedArray(),
            )

        // Track 1, at [offsetMs] into its cluster, a key frame.
        private fun block(offsetMs: Int): ByteArray =
            Ebml.element(
                SIMPLE_BLOCK,
                byteArrayOf(0x81.toByte()) +
                    ByteBuffer.allocate(Short.SIZE_BYTES).putShort(offsetMs.toShort()).array() +
                    byteArrayOf(0x80.toByte()) +
                    ByteArray(FRAME_BYTES) { 0x5A },
            )

        private fun cuePoint(atMs: Long, clusterAt: Long): ByteArray =
            Ebml.element(
                CUE_POINT,
                Ebml.uint(CUE_TIME, atMs),
                Ebml.element(CUE_TRACK_POSITIONS, Ebml.uint(CUE_TRACK, 1), Ebml.uint(CUE_CLUSTER_POSITION, clusterAt)),
            )

        private fun seekHead(cuesAt: Long): ByteArray =
            Ebml.element(
                SEEK_HEAD,
                Ebml.element(SEEK, Ebml.element(SEEK_ID, CUES_ID), Ebml.uint(SEEK_POSITION, cuesAt)),
            )
    }
}
