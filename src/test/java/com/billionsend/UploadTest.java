package com.billionsend;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;

import com.billionsend.contract.ContractMock;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** The three operations that upload a file as {@code multipart/form-data}. */
class UploadTest extends MockTestBase {
  static final byte[] PNG = {(byte) 0x89, 'P', 'N', 'G', '\r', '\n', 0x1a, '\n', 0, (byte) 0xff, '\r', '\n'};
  static final byte[] JPEG = {(byte) 0xff, (byte) 0xd8, (byte) 0xff, 1};
  static final byte[] WEBP = "RIFF0000WEBPrest".getBytes(StandardCharsets.US_ASCII);
  static final byte[] CSV = "Email,Name\nana@example.com,Ana \u00e9\n".getBytes(StandardCharsets.UTF_8);

  @Test
  void sendsEveryFieldOfAContactImport() {
    Map<String, Object> form = new LinkedHashMap<>();
    form.put("file", FileUpload.of("contacts.csv", CSV));
    form.put("column_map", Map.of("email", "Email"));
    form.put("on_conflict", "upsert");
    form.put("segments", "[{\"id\":\"" + ID + "\"}]");
    form.put("topics", null);
    client().contacts().imports().create(form);
    Map<String, ContractMock.Part> parts = mock.hits.get(0).parts();
    assertEquals(List.of("file", "column_map", "on_conflict", "segments"), List.copyOf(parts.keySet()));
    assertEquals("contacts.csv", parts.get("file").fileName());
    assertEquals("text/csv", parts.get("file").contentType());
    assertArrayEquals(CSV, parts.get("file").content());
    assertEquals("{\"email\":\"Email\"}", parts.get("column_map").text());
    assertEquals("upsert", parts.get("on_conflict").text());
    assertEquals("[{\"id\":\"" + ID + "\"}]", parts.get("segments").text());
    assertNull(parts.get("column_map").fileName());
    assertNull(mock.hits.get(0).header("idempotency-key"));
  }

  @Test
  void uploadsALogoFromAPathAndFromBytes(@TempDir Path dir) throws Exception {
    Path file = Files.write(dir.resolve("acme.png"), PNG);
    client().brand().logo().upload(Map.of("file", FileUpload.of(file)));
    client().domains().unsubscribePage().logo().upload(ID, Map.of("file", FileUpload.of(JPEG)));
    client().brand().logo().upload(Map.of("file", FileUpload.of(WEBP)));
    ContractMock.Part first = mock.hits.get(0).parts().get("file");
    assertEquals("acme.png", first.fileName());
    assertEquals("image/png", first.contentType());
    assertArrayEquals(PNG, first.content());
    ContractMock.Part second = mock.hits.get(1).parts().get("file");
    assertEquals("file.jpg", second.fileName());
    assertEquals("image/jpeg", second.contentType());
    assertEquals("/domains/" + ID + "/unsubscribe-page/logo", mock.hits.get(1).rawPath);
    assertEquals("file.webp", mock.hits.get(2).parts().get("file").fileName());
  }

  @Test
  void keepsAFileNameInsideItsHeaderLineAndNonAsciiNamesAsUtf8() {
    client().brand().logo().upload(Map.of("file", FileUpload.of("a\"b\r\nc-\u00e9.png", PNG)));
    assertEquals("a%22b%0D%0Ac-\u00e9.png", mock.hits.get(0).parts().get("file").fileName());
  }

  @Test
  void keepsItsContentWhenTheCallersBytesChange() {
    byte[] bytes = PNG.clone();
    FileUpload upload = FileUpload.of("logo.png", bytes, "image/png");
    bytes[0] = 0;
    upload.content()[1] = 0;
    assertArrayEquals(PNG, upload.content());
  }

  @Test
  void refusesAFileThatIsNotAFileUploadAndAnUnreadablePathOrContentType(@TempDir Path dir) {
    assertThrows(IllegalArgumentException.class, () -> client().brand().logo().upload(Map.of("file", PNG)));
    assertThrows(IllegalArgumentException.class, () -> client().brand().logo().upload(Map.of("file", dir)));
    assertThrows(UncheckedIOException.class, () -> FileUpload.of(dir.resolve("missing.png")));
    assertThrows(IllegalArgumentException.class, () -> FileUpload.of("a.png", PNG, "image/png\r\nx: y"));
    assertEquals(0, mock.hits.size());
  }

  @Test
  void neverRepeatsAnUploadAfterA5xx() {
    for (String key : List.of("PUT /brand/logo", "PUT /domains/{id}/unsubscribe-page/logo", "POST /contacts/imports")) {
      mock.reply(key, 503, ContractMock.error(503, "internal_error", "Busy"), Map.of("retry-after", "0"));
    }
    Map<String, Object> logo = Map.of("file", FileUpload.of(PNG));
    assertThrows(ApiException.class, () -> client().brand().logo().upload(logo));
    assertThrows(ApiException.class, () -> client().domains().unsubscribePage().logo().upload(ID, logo));
    assertThrows(ApiException.class, () -> client().contacts().imports().create(Map.of("file", FileUpload.of("c.csv", CSV))));
    assertEquals(3, mock.hits.size());
  }

  @Test
  void neverRepeatsAnUploadAfterADroppedConnectionOrATimeout() {
    mock.drop("PUT /brand/logo");
    Map<String, Object> logo = Map.of("file", FileUpload.of(PNG));
    assertThrows(ApiConnectionException.class, () -> client().brand().logo().upload(logo));
    assertEquals(1, mock.hits.size());
    mock.replyAfter("PUT /brand/logo", 1_000);
    assertThrows(
        ApiTimeoutException.class,
        () -> builder().timeout(Duration.ofMillis(200)).build().brand().logo().upload(logo));
    assertEquals(2, mock.hits.size());
    assertEquals(0, sleeps.size());
  }

  @Test
  void repeatsAnUploadRefusedWith429WithTheSameBytes() {
    mock.reply("PUT /brand/logo", 429, ContractMock.error(429, "rate_limit_exceeded", "Slow"), Map.of("retry-after", "1"));
    assertNotNull(client().brand().logo().upload(Map.of("file", FileUpload.of(PNG))));
    assertEquals(2, mock.hits.size());
    assertArrayEquals(mock.hits.get(0).bytes, mock.hits.get(1).bytes);
    assertEquals(List.of(1000L), sleeps);
  }

  @Test
  void stillDeletesALogoAgainAfterA5xx() {
    mock.reply("DELETE /brand/logo", 503, ContractMock.error(503, "internal_error", "Busy"), Map.of("retry-after", "0"));
    client().brand().logo().delete();
    assertEquals(2, mock.hits.size());
  }
}
