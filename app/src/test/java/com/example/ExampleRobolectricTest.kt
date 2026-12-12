package com.example

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.google.firebase.FirebaseApp
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ExampleRobolectricTest {

  @Test
  fun `read string from context`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val appName = context.getString(R.string.app_name)
    assertEquals("RelayPulse", appName)
  }

  @Test
  fun `app initializes Firebase from the bundled configuration`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    FirebaseApp.getApps(context).forEach(FirebaseApp::delete)

    assertTrue(initializeFirebaseIfConfigured(context))
  }

  @Test
  fun `bundled Firebase configuration exposes a web client id`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val resourceId = context.resources.getIdentifier(
      "default_web_client_id",
      "string",
      context.packageName,
    )

    assertTrue(resourceId != 0)
    assertTrue(context.getString(resourceId).isNotBlank())
  }
}
