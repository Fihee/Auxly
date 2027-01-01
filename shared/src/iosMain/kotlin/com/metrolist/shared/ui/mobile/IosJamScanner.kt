@file:OptIn(ExperimentalForeignApi::class)

package com.metrolist.shared.ui.mobile

import kotlinx.cinterop.ExperimentalForeignApi
import platform.AVFoundation.AVCaptureConnection
import platform.AVFoundation.AVCaptureDevice
import platform.AVFoundation.AVCaptureDeviceInput
import platform.AVFoundation.AVCaptureMetadataOutput
import platform.AVFoundation.AVCaptureMetadataOutputObjectsDelegateProtocol
import platform.AVFoundation.AVCaptureOutput
import platform.AVFoundation.AVCaptureSession
import platform.AVFoundation.AVCaptureVideoPreviewLayer
import platform.AVFoundation.AVLayerVideoGravityResizeAspectFill
import platform.AVFoundation.AVMediaTypeAudio
import platform.AVFoundation.AVMediaTypeVideo
import platform.AVFoundation.AVMetadataMachineReadableCodeObject
import platform.AVFoundation.AVMetadataObjectTypeQRCode
import platform.AVFoundation.requestAccessForMediaType
import platform.UIKit.UIAction
import platform.UIKit.UIBarButtonItem
import platform.UIKit.UIBarButtonSystemItem
import platform.UIKit.UINavigationController
import platform.UIKit.UIViewController
import platform.UIKit.navigationItem
import platform.darwin.DISPATCH_QUEUE_PRIORITY_DEFAULT
import platform.darwin.NSObject
import platform.darwin.dispatch_async
import platform.darwin.dispatch_get_global_queue
import platform.darwin.dispatch_get_main_queue

/** Asks for the microphone the first time. */
internal fun withIosMicrophone(
    action: () -> Unit,
    onDenied: () -> Unit,
) {
    AVCaptureDevice.requestAccessForMediaType(AVMediaTypeAudio) { granted ->
        dispatch_async(dispatch_get_main_queue()) { if (granted) action() else onDenied() }
    }
}

/** Shows the camera until it reads a QR code or the user closes it. */
internal fun scanIosJamCode(
    presenter: UIViewController,
    onCode: (String) -> Unit,
    onUnavailable: () -> Unit,
) {
    AVCaptureDevice.requestAccessForMediaType(AVMediaTypeVideo) { granted ->
        dispatch_async(dispatch_get_main_queue()) {
            val device = if (granted) AVCaptureDevice.defaultDeviceWithMediaType(AVMediaTypeVideo) else null
            val input = device?.let { AVCaptureDeviceInput.deviceInputWithDevice(it, null) }
            if (input == null) {
                onUnavailable()
            } else {
                var top = presenter
                while (top.presentedViewController != null) top = checkNotNull(top.presentedViewController)
                val scanner = UINavigationController(rootViewController = JamScannerController(input, onCode))
                top.presentViewController(scanner, animated = true, completion = null)
            }
        }
    }
}

private class JamScannerController(
    input: AVCaptureDeviceInput,
    onCode: (String) -> Unit,
) : UIViewController(nibName = null, bundle = null) {
    private val session = AVCaptureSession()
    private val preview = AVCaptureVideoPreviewLayer(session = session)

    // The output holds its delegate weakly.
    private val reader =
        JamCodeReader { code ->
            dismissViewControllerAnimated(true) { onCode(code) }
        }

    init {
        val output = AVCaptureMetadataOutput()
        if (session.canAddInput(input)) session.addInput(input)
        if (session.canAddOutput(output)) {
            session.addOutput(output)
            output.setMetadataObjectsDelegate(reader, dispatch_get_main_queue())
            // QR codes are available only after the camera input is attached.
            if (AVMetadataObjectTypeQRCode in output.availableMetadataObjectTypes) {
                output.metadataObjectTypes = listOf(AVMetadataObjectTypeQRCode)
            }
        }
        preview.videoGravity = AVLayerVideoGravityResizeAspectFill
        navigationItem.rightBarButtonItem =
            UIBarButtonItem(
                barButtonSystemItem = UIBarButtonSystemItem.UIBarButtonSystemItemClose,
                primaryAction = UIAction.actionWithHandler { dismissViewControllerAnimated(true, completion = null) },
            )
    }

    override fun viewDidLoad() {
        super.viewDidLoad()
        view.layer.addSublayer(preview)
    }

    override fun viewDidLayoutSubviews() {
        super.viewDidLayoutSubviews()
        preview.frame = view.bounds
        // Interface and capture orientations share their raw values.
        view.window?.windowScene?.let { preview.connection?.videoOrientation = it.interfaceOrientation }
    }

    override fun viewWillAppear(animated: Boolean) {
        super.viewWillAppear(animated)
        // Starting the camera blocks its thread for a moment.
        onCameraQueue { session.startRunning() }
    }

    override fun viewDidDisappear(animated: Boolean) {
        super.viewDidDisappear(animated)
        onCameraQueue { session.stopRunning() }
    }

    private fun onCameraQueue(action: () -> Unit) {
        dispatch_async(dispatch_get_global_queue(DISPATCH_QUEUE_PRIORITY_DEFAULT.toLong(), 0u), action)
    }
}

private class JamCodeReader(
    private val onCode: (String) -> Unit,
) : NSObject(),
    AVCaptureMetadataOutputObjectsDelegateProtocol {
    private var finished = false

    override fun captureOutput(
        output: AVCaptureOutput,
        didOutputMetadataObjects: List<*>,
        fromConnection: AVCaptureConnection,
    ) {
        if (finished) return
        val code = didOutputMetadataObjects.firstNotNullOfOrNull { (it as? AVMetadataMachineReadableCodeObject)?.stringValue } ?: return
        finished = true
        onCode(code)
    }
}
