/*
 * Copyright Amazon.com, Inc. or its affiliates. All Rights Reserved.
 * SPDX-License-Identifier: Apache-2.0
 */

package com.amazonaws.services.chime.sdkdemo.session

import com.amazonaws.services.chime.sdk.meetings.audiovideo.video.VideoPriority
import com.amazonaws.services.chime.sdk.meetings.audiovideo.video.VideoResolution
import org.junit.Assert.assertEquals
import org.junit.Test

class VideoSubscriptionTest {
    @Test
    fun `without a choice the featured video gets high and the rest medium`() {
        assertEquals(VideoPriority.High to VideoResolution.High, videoSubscription("a", featured = "a", resolution = null, priority = null))
        assertEquals(VideoPriority.Medium to VideoResolution.Medium, videoSubscription("b", featured = "a", resolution = null, priority = null))
    }

    @Test
    fun `a chosen resolution or priority wins over the featured default`() {
        assertEquals(VideoPriority.High to VideoResolution.Low, videoSubscription("a", featured = "a", resolution = VideoResolution.Low, priority = null))
        assertEquals(VideoPriority.Lowest to VideoResolution.Medium, videoSubscription("b", featured = "a", resolution = null, priority = VideoPriority.Lowest))
        assertEquals(VideoPriority.Highest to VideoResolution.High, videoSubscription("b", featured = null, resolution = VideoResolution.High, priority = VideoPriority.Highest))
    }

    @Test
    fun `content always gets the highest priority and high resolution`() {
        assertEquals(VideoPriority.Highest to VideoResolution.High, videoSubscription("a#content", featured = null, resolution = VideoResolution.Low, priority = VideoPriority.Lowest))
    }

    @Test
    fun `the menus offer the old demo's values lowest first`() {
        assertEquals(listOf("Low", "Medium", "High"), TILE_VIDEO_RESOLUTIONS.map { it.second })
        assertEquals(listOf(VideoResolution.Low, VideoResolution.Medium, VideoResolution.High), TILE_VIDEO_RESOLUTIONS.map { it.first })
        assertEquals(listOf("Lowest", "Low", "Medium", "High", "Highest"), TILE_VIDEO_PRIORITIES.map { it.second })
        assertEquals(VideoPriority.values().toList(), TILE_VIDEO_PRIORITIES.map { it.first })
    }
}
