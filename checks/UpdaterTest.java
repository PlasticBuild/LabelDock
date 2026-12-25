package dev.plasticbuild.label;

import static org.junit.Assert.*;

import android.app.Activity;
import android.content.pm.PackageInfo;
import android.content.pm.Signature;
import android.content.pm.SigningInfo;
import java.io.IOException;
import java.net.URL;
import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.android.controller.ActivityController;
import org.robolectric.annotation.Config;
import org.robolectric.shadow.api.Shadow;
import org.robolectric.shadows.ShadowSigningInfo;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34, manifest = Config.NONE)
public class UpdaterTest {
  private static JSONObject release(String tag, String name) throws Exception {
    String url = "https://github.com/PlasticBuild/LabelDock/releases/download/" + tag + "/" + name;
    JSONObject asset =
        new JSONObject()
            .put("name", name)
            .put("browser_download_url", url)
            .put("state", "uploaded")
            .put("size", 400000)
            .put("digest", "sha256:" + new String(new char[64]).replace('\0', '0'));
    return new JSONObject()
        .put("draft", false)
        .put("prerelease", false)
        .put("tag_name", tag)
        .put("assets", new JSONArray().put(asset));
  }

  @Test public void acceptsOnlyNewerStableLabelDockVersions() throws Exception {
    for (String name : new String[] {"LabelDock.apk", "LabelDock-0.10.0.apk"}) {
      JSONObject json = release("v0.10.0", name);
      assertEquals("0.10.0", UpdateRelease.parse(json, "0.9.7").version);
      assertNull(UpdateRelease.parse(json, "0.10.0"));
      assertNull(UpdateRelease.parse(json, "0.11.3"));
    }
    for (String flag : new String[] {"draft", "prerelease"}) {
      JSONObject json = release("v0.10.0", "LabelDock.apk").put(flag, true);
      assertThrows(IOException.class, () -> UpdateRelease.parse(json, "0.9.7"));
    }
    for (String tag : new String[] {"v1.1", "v2.0.0-beta", "../v0.3.0", "v9999999.0.0"})
      assertThrows(IOException.class, () -> UpdateRelease.parse(release(tag, "LabelDock.apk"), "0.1.0"));
  }

  @Test public void rejectsWrongAssetSourceStateSizeAndDigest() throws Exception {
    for (String key : new String[] {"name", "digest", "size", "browser_download_url", "state"}) {
      JSONObject json = release("v0.2.0", "LabelDock.apk");
      JSONObject asset = json.getJSONArray("assets").getJSONObject(0);
      asset.put(key, key.equals("size") ? 100000000 : "unexpected");
      assertThrows(IOException.class, () -> UpdateRelease.parse(json, "0.1.0"));
    }
    JSONObject json = release("v0.2.0", "LabelDock.apk");
    UpdateRelease release = UpdateRelease.parse(json, "0.1.0");
    byte[] hash = new byte[32];
    release.verifyDownload(400000, hash);
    assertThrows(IOException.class, () -> release.verifyDownload(399999, hash));
    hash[0] = 5;
    assertThrows(IOException.class, () -> release.verifyDownload(400000, hash));
    json.getJSONArray("assets").getJSONObject(0).remove("digest");
    assertThrows(IOException.class, () -> UpdateRelease.parse(json, "0.1.0"));
  }

  @Test public void redirectsAreLimitedToGitHubAssetHosts() throws Exception {
    assertTrue(UpdateRelease.trustedRedirect(new URL("https://release-assets.githubusercontent.com/file")));
    assertTrue(UpdateRelease.trustedRedirect(new URL("https://objects.githubusercontent.com/file")));
    for (String url : new String[] {
        "http://objects.githubusercontent.com/file",
        "https://objects.githubusercontent.com.invalid/file",
        "https://objects.githubusercontent.com:4443/file",
        "https://objects.githubusercontent.com@invalid.example/file"}) {
      assertFalse(UpdateRelease.trustedRedirect(new URL(url)));
    }
  }

  private static PackageInfo apk(String version, int code, String signer) {
    PackageInfo info = new PackageInfo();
    info.packageName = "dev.plasticbuild.labeldock";
    info.versionName = version;
    info.setLongVersionCode(code);
    info.signingInfo = Shadow.newInstanceOf(SigningInfo.class);
    ShadowSigningInfo signing = Shadow.extract(info.signingInfo);
    signing.setSignatures(new Signature[] {new Signature(signer)});
    return info;
  }

  @Test public void requiresSamePackageAndSignerAndHigherBuild() {
    PackageInfo old = apk("0.1.0", 1, "1234");
    PackageInfo next = apk("0.2.0", 2, "1234");
    Updates.verifyCandidate(old, next, "0.2.0");
    assertThrows(SecurityException.class, () -> Updates.verifyCandidate(old, next, "0.2.1"));
    assertThrows(SecurityException.class, () -> Updates.verifyCandidate(old, apk("0.2.0",1,"1234"), "0.2.0"));
    assertThrows(SecurityException.class, () -> Updates.verifyCandidate(old, apk("0.2.0",2,"4321"), "0.2.0"));
    next.packageName = "dev.plasticbuild.label";
    assertThrows(SecurityException.class, () -> Updates.verifyCandidate(old, next, "0.2.0"));
  }

  @Test public void preferenceSurvivesReopeningAndProviderIsScopedToLabelDock() {
    assertEquals("dev.plasticbuild.labeldock.updates", UpdateProvider.URI.getAuthority());
    try (ActivityController<Activity> controller = Robolectric.buildActivity(Activity.class).setup()) {
      Activity owner = controller.get();
      Updates initial = new Updates(owner);
      assertTrue(initial.automatic());
      initial.setAutomatic(false);
      initial.close();
      Updates reopened = new Updates(owner);
      assertFalse(reopened.automatic());
      reopened.onResume();
      assertFalse(owner.getSharedPreferences("updates", 0).contains("checked"));
      reopened.onPause();
      reopened.close();
    }
  }
}
