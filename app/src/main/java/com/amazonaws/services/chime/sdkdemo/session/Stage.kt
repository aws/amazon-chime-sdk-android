/*
 * Copyright Amazon.com, Inc. or its affiliates. All Rights Reserved.
 * SPDX-License-Identifier: Apache-2.0
 */

package com.amazonaws.services.chime.sdkdemo.session

sealed class StageItem {
    abstract val key: String
    abstract val attendeeId: String

    data class Video(val tile: TileInfo) : StageItem() {
        override val key = "tile-${tile.tileId}"
        override val attendeeId = tile.attendeeId
    }

    data class Avatar(val participant: Participant) : StageItem() {
        override val key = "avatar-${participant.attendeeId}"
        override val attendeeId = participant.attendeeId
    }
}

enum class StageShape { Empty, Alone, Pip, Featured, Grid }

class StageModel(
    val shape: StageShape,
    val featured: StageItem?,
    val others: List<StageItem>,
    val self: StageItem?,
    val page: Int,
    val hasPrevious: Boolean,
    val hasNext: Boolean
)

/** Which tiles the stage shows and how; see the JS demo's stagePolicy. */
object Stage {
    const val PAGE_SIZE = 25

    /** Attendees with video first, then the rest, in join order; content and self are not paged. */
    fun pagedAttendees(c: MeetingController): List<Participant> {
        val withVideo = c.tiles.values.filter { !it.isLocal && !it.isContent }.map { it.attendeeId }.toSet()
        val people = c.participants.values.filter { !it.isContent && !it.isSelf }.sortedBy { it.joinOrder }
        return people.filter { it.attendeeId in withVideo } +
            people.filter { it.attendeeId !in withVideo && !c.videoOnlyStage }
    }

    fun pageAttendeeIds(c: MeetingController): List<String> {
        val all = pagedAttendees(c)
        val start = (c.page * PAGE_SIZE).coerceAtMost(maxOf(0, all.size - 1) / PAGE_SIZE * PAGE_SIZE)
        return all.drop(start).take(PAGE_SIZE).map { it.attendeeId }
    }

    fun model(c: MeetingController): StageModel {
        val all = pagedAttendees(c)
        val pages = maxOf(1, (all.size + PAGE_SIZE - 1) / PAGE_SIZE)
        val page = c.page.coerceIn(0, pages - 1)
        val pageIds = all.drop(page * PAGE_SIZE).take(PAGE_SIZE).map { it.attendeeId }
        val tilesByAttendee = c.tiles.values.groupBy { it.attendeeId }
        fun itemFor(id: String): StageItem? {
            tilesByAttendee[id]?.firstOrNull()?.let { return StageItem.Video(it) }
            val participant = c.participants[id] ?: return null
            return StageItem.Avatar(participant)
        }
        val pageItems = pageIds.mapNotNull { itemFor(it) }
        val content = c.tiles.values.firstOrNull { it.isContent }?.let { StageItem.Video(it) }
        val selfTile = c.tiles.values.firstOrNull { it.isLocal }
        val self: StageItem? = when {
            c.selfViewHidden -> null
            selfTile != null -> StageItem.Video(selfTile)
            c.videoOnlyStage -> null
            else -> c.participants[c.selfAttendeeId]?.let { StageItem.Avatar(it) }
        }

        val featured: StageItem? = content
            ?: c.pinned?.let { itemFor(it) }
            ?: if (c.layout == StageLayout.Gallery) null else {
                val speaker = c.featuredSpeaker?.takeIf { it in pageIds } ?: pageIds.firstOrNull()
                speaker?.let { itemFor(it) }
            }
        val rest = pageItems.filter { it.key != featured?.key }
        val n = rest.size + (if (featured != null) 1 else 0) + (if (self != null) 1 else 0)
        val shape = when {
            featured == null && rest.isEmpty() && self == null -> StageShape.Empty
            featured != null && (c.layout == StageLayout.Spotlight || n == 1) -> StageShape.Alone
            featured != null && rest.isEmpty() && self != null -> StageShape.Pip
            featured != null -> StageShape.Featured
            else -> StageShape.Grid
        }
        return StageModel(shape, featured, rest, self, page, page > 0, page < pages - 1)
    }
}
