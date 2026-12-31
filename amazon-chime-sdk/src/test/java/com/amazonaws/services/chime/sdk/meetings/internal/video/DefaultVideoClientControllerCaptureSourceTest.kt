/*
 * Copyright Amazon.com, Inc. or its affiliates. All Rights Reserved.
 * SPDX-License-Identifier: Apache-2.0
 */

package com.amazonaws.services.chime.sdk.meetings.internal.video

import android.content.Context
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager
import android.hardware.camera2.CameraMetadata
import com.amazonaws.services.chime.sdk.meetings.TestConstant
import com.amazonaws.services.chime.sdk.meetings.analytics.EventAnalyticsController
import com.amazonaws.services.chime.sdk.meetings.analytics.EventAttributeName
import com.amazonaws.services.chime.sdk.meetings.analytics.EventAttributes
import com.amazonaws.services.chime.sdk.meetings.analytics.EventName
import com.amazonaws.services.chime.sdk.meetings.audiovideo.video.VideoSource
import com.amazonaws.services.chime.sdk.meetings.audiovideo.video.capture.DefaultCameraCaptureSource
import com.amazonaws.services.chime.sdk.meetings.audiovideo.video.gl.EglCore
import com.amazonaws.services.chime.sdk.meetings.audiovideo.video.gl.EglCoreFactory
import com.amazonaws.services.chime.sdk.meetings.device.MediaDeviceType
import com.amazonaws.services.chime.sdk.meetings.session.MeetingSessionConfiguration
import com.amazonaws.services.chime.sdk.meetings.utils.logger.Logger
import io.mockk.MockKAnnotations
import io.mockk.MockKMatcherScope
import io.mockk.coVerify
import io.mockk.every
import io.mockk.impl.annotations.InjectMockKs
import io.mockk.impl.annotations.MockK
import io.mockk.just
import io.mockk.mockk
import io.mockk.mockkConstructor
import io.mockk.runs
import io.mockk.unmockkConstructor
import io.mockk.verify
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.test.runBlockingTest
import org.junit.After
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class DefaultVideoClientControllerCaptureSourceTest {
    @MockK(relaxed = true)
    private lateinit var mockLogger: Logger

    @MockK(relaxed = true)
    private lateinit var mockVideoClientStateController: VideoClientStateController

    @MockK(relaxed = true)
    private lateinit var mockVideoClientObserver: VideoClientObserver

    @MockK
    private lateinit var mockConfiguration: MeetingSessionConfiguration

    @MockK
    private lateinit var mockVideoClientFactory: DefaultVideoClientFactory

    @MockK
    private lateinit var mockEglCoreFactory: EglCoreFactory

    @MockK(relaxed = true)
    private lateinit var mockEventAnalyticsController: EventAnalyticsController

    @MockK(relaxed = true)
    private lateinit var mockEglCore: EglCore

    @MockK
    private lateinit var mockVideoSource: VideoSource

    private lateinit var mockContext: Context

    private lateinit var mockCameraManager: CameraManager

    @InjectMockKs
    private lateinit var testVideoClientController: DefaultVideoClientController

    @Before
    fun setUp() {
        mockContext = mockk()
        mockCameraManager = mockk(relaxed = true)
        every { mockContext.getSystemService(any()) } returns mockCameraManager

        mockkConstructor(DefaultCameraCaptureSource::class)
        every { anyConstructed<DefaultCameraCaptureSource>().start() } just runs
        every { anyConstructed<DefaultCameraCaptureSource>().stop() } just runs
        every { anyConstructed<DefaultCameraCaptureSource>().release() } just runs
        every { anyConstructed<DefaultCameraCaptureSource>().switchCamera() } just runs

        MockKAnnotations.init(this, relaxUnitFun = true)
        every { mockEglCoreFactory.createEglCore() } returns mockEglCore
        every { mockVideoClientStateController.canAct(any()) } returns true
        testVideoClientController.start()
    }

    @After
    fun tearDown() {
        unmockkConstructor(DefaultCameraCaptureSource::class)
    }

    @Test
    fun `stopAndDestroy should stop and release internal camera capture source if it was used`() {
        testVideoClientController.startLocalVideo()

        stopAndDestroyAndWait(releases = 1)

        verify(exactly = 1) { anyConstructed<DefaultCameraCaptureSource>().stop() }
    }

    @Test
    fun `stopAndDestroy should not touch internal camera capture source when app supplies its own source`() {
        testVideoClientController.startLocalVideo(mockVideoSource)

        stopAndDestroyAndWait(releases = 0)

        verify(exactly = 0) { anyConstructed<DefaultCameraCaptureSource>().stop() }
    }

    @Test
    fun `startLocalVideo should create a new internal camera capture source after stopAndDestroy`() {
        testVideoClientController.startLocalVideo()
        stopAndDestroyAndWait(releases = 1)

        testVideoClientController.start()
        testVideoClientController.startLocalVideo()
        runBlockingTest {
            testVideoClientController.stopAndDestroy()
        }

        verify(exactly = 2) { anyConstructed<DefaultCameraCaptureSource>().start() }
        coVerify(exactly = 2, timeout = TestConstant.globalScopeTimeoutMs) {
            anyConstructed<DefaultCameraCaptureSource>().release()
        }
    }

    @Test
    fun `switchCamera without an internal camera capture source should not create one`() {
        testVideoClientController.switchCamera()

        stopAndDestroyAndWait(releases = 0)

        verify(exactly = 0) { anyConstructed<DefaultCameraCaptureSource>().switchCamera() }
    }

    @Test
    fun `switchCamera before startLocalVideo should switch the internal camera capture source when it is created`() {
        testVideoClientController.switchCamera()

        testVideoClientController.startLocalVideo()

        verify(exactly = 1) { anyConstructed<DefaultCameraCaptureSource>().switchCamera() }
    }

    @Test
    fun `switchCamera twice before startLocalVideo should leave the internal camera capture source on its default camera`() {
        testVideoClientController.switchCamera()
        testVideoClientController.switchCamera()

        testVideoClientController.startLocalVideo()

        verify(exactly = 0) { anyConstructed<DefaultCameraCaptureSource>().switchCamera() }
    }

    @Test
    fun `startLocalVideo after stopAndDestroy should select only the camera the previous internal source used`() {
        var cameraIds = arrayOf("1")
        every { mockCameraManager.cameraIdList } answers { cameraIds }
        every { mockCameraManager.getCameraCharacteristics("0") } returns cameraCharacteristics(CameraMetadata.LENS_FACING_FRONT)
        every { mockCameraManager.getCameraCharacteristics("1") } returns cameraCharacteristics(CameraMetadata.LENS_FACING_BACK)
        testVideoClientController.startLocalVideo()
        stopAndDestroyAndWait(releases = 1)

        cameraIds = arrayOf("0", "1")
        testVideoClientController.start()
        testVideoClientController.startLocalVideo()

        verify(exactly = 0) { mockEventAnalyticsController.publishEvent(EventName.videoInputSelected, videoDeviceType(MediaDeviceType.VIDEO_FRONT_CAMERA), false) }
        verify(exactly = 2) { mockEventAnalyticsController.publishEvent(EventName.videoInputSelected, videoDeviceType(MediaDeviceType.VIDEO_BACK_CAMERA), false) }
    }

    @Test
    fun `stopAndDestroy during startLocalVideo should stop and release the internal camera capture source`() {
        val eglCoreReleased = CountDownLatch(1)
        every { mockEglCore.release() } answers { eglCoreReleased.countDown() }
        var stopRequested = false
        every { mockVideoClientStateController.canAct(any()) } answers {
            if (!stopRequested) {
                stopRequested = true
                testVideoClientController.stopAndDestroy()
                eglCoreReleased.await(500, TimeUnit.MILLISECONDS)
            }
            true
        }

        testVideoClientController.startLocalVideo()

        assertTrue(eglCoreReleased.await(TestConstant.globalScopeTimeoutMs, TimeUnit.MILLISECONDS))
        verify(exactly = 1) { anyConstructed<DefaultCameraCaptureSource>().start() }
        verify(exactly = 1) { anyConstructed<DefaultCameraCaptureSource>().stop() }
        verify(exactly = 1) { anyConstructed<DefaultCameraCaptureSource>().release() }
    }

    private fun stopAndDestroyAndWait(releases: Int) {
        runBlockingTest {
            testVideoClientController.stopAndDestroy()
        }
        coVerify(exactly = 1, timeout = TestConstant.globalScopeTimeoutMs) { mockEglCore.release() }
        verify(exactly = releases) { anyConstructed<DefaultCameraCaptureSource>().release() }
    }

    private fun cameraCharacteristics(lensFacing: Int): CameraCharacteristics {
        val characteristics: CameraCharacteristics = mockk()
        every { characteristics.get(CameraCharacteristics.LENS_FACING) } returns lensFacing
        return characteristics
    }

    private fun MockKMatcherScope.videoDeviceType(type: MediaDeviceType): EventAttributes =
        match { it[EventAttributeName.videoDeviceType] == type.toString() }
}
