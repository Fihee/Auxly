package com.metrolist.opus;

import android.os.Build;
import androidx.annotation.Nullable;
import androidx.annotation.OptIn;
import androidx.media3.common.util.UnstableApi;
import androidx.media3.decoder.opus.OpusLibrary;

/**
 * A 48 kHz microphone or voice output with the lowest delay the device offers. Packets hold 240 samples. One thread opens,
 * uses and closes a stream.
 */
public final class VoiceStream {
  private final long handle;

  private VoiceStream(long handle) {
    this.handle = handle;
  }

  @OptIn(markerClass = UnstableApi.class)
  public static boolean isAvailable() {
    return Build.VERSION.SDK_INT >= 27 && OpusLibrary.isAvailable() && nativeIsSupported();
  }

  /** Opens the microphone with this AudioDeviceInfo id, or the default one for 0. */
  @Nullable
  public static VoiceStream openInput(int deviceId) {
    return open(true, deviceId);
  }

  @Nullable
  public static VoiceStream openOutput() {
    return open(false, 0);
  }

  @Nullable
  private static VoiceStream open(boolean input, int deviceId) {
    long handle = isAvailable() ? nativeOpen(input, deviceId) : 0;
    return handle == 0 ? null : new VoiceStream(handle);
  }

  /** Waits for the next packet. Returns false when the microphone stopped. */
  public boolean read(short[] packet) {
    return nativeRead(handle, packet);
  }

  public void push(short[] packet) {
    nativePush(handle, packet);
  }

  public void setCushion(int frames) {
    nativeSetCushion(handle, frames);
  }

  public int gaps() {
    return nativeGaps(handle);
  }

  public boolean hasFailed() {
    return nativeHasFailed(handle);
  }

  public void close() {
    nativeClose(handle);
  }

  private static native boolean nativeIsSupported();

  private static native long nativeOpen(boolean input, int deviceId);

  private static native void nativeClose(long handle);

  private static native boolean nativeRead(long handle, short[] packet);

  private static native void nativePush(long handle, short[] packet);

  private static native void nativeSetCushion(long handle, int frames);

  private static native int nativeGaps(long handle);

  private static native boolean nativeHasFailed(long handle);
}
