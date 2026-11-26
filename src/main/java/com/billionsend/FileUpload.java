package com.billionsend;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Locale;
import java.util.Objects;

/**
 * A file to upload with an operation that takes {@code multipart/form-data}: the value of its
 * {@code file} field ({@code brand().logo().upload}, {@code
 * domains().unsubscribePage().logo().upload} and {@code contacts().imports().create}).
 *
 * <pre>{@code
 * client.brand().logo().upload(Map.of("file", FileUpload.of(Path.of("logo.png"))));
 * }</pre>
 *
 * <p>The content is held in memory, so that a request refused with a 429 can send it again.
 */
public final class FileUpload {
  private final String fileName;
  private final String contentType;
  private final byte[] content;

  private FileUpload(String fileName, byte[] content, String contentType) {
    this.fileName = fileName;
    this.content = content;
    this.contentType = contentType;
  }

  /**
   * A file read from disk now, under its own name.
   *
   * @param file the path
   * @return the upload
   * @throws UncheckedIOException when the file cannot be read
   */
  public static FileUpload of(Path file) {
    Path name = Objects.requireNonNull(file, "file").getFileName();
    byte[] content;
    try {
      content = Files.readAllBytes(file);
    } catch (IOException e) {
      throw new UncheckedIOException(e);
    }
    return of(name == null ? "file" : name.toString(), content);
  }

  /**
   * Bytes without a name: called {@code file}, with the extension of the image they are when they
   * are a PNG, JPEG or WebP.
   *
   * @param content the file's content
   * @return the upload
   */
  public static FileUpload of(byte[] content) {
    String kind = imageKind(Objects.requireNonNull(content, "content"));
    String name = kind == null ? "file" : "file." + (kind.equals("jpeg") ? "jpg" : kind);
    return of(name, content);
  }

  /**
   * Bytes under a file name; the content type is judged from the bytes (PNG, JPEG, WebP), then from
   * the name.
   *
   * @param fileName the name sent with the upload
   * @param content the file's content
   * @return the upload
   */
  public static FileUpload of(String fileName, byte[] content) {
    Objects.requireNonNull(fileName, "fileName");
    Objects.requireNonNull(content, "content");
    return of(fileName, content, contentTypeOf(fileName, content));
  }

  /**
   * Bytes under a file name with a content type.
   *
   * @param fileName the name sent with the upload
   * @param content the file's content
   * @param contentType the part's content type, such as {@code text/csv}
   * @return the upload
   */
  public static FileUpload of(String fileName, byte[] content, String contentType) {
    Objects.requireNonNull(fileName, "fileName");
    Objects.requireNonNull(content, "content");
    Objects.requireNonNull(contentType, "contentType");
    if (!contentType.chars().allMatch(c -> c >= 0x20 && c < 0x7f)) {
      throw new IllegalArgumentException("contentType must be printable ASCII");
    }
    return new FileUpload(fileName, content.clone(), contentType);
  }

  /** The name sent with the upload. */
  public String fileName() {
    return fileName;
  }

  /** The content type of the part. */
  public String contentType() {
    return contentType;
  }

  /** A copy of the content. */
  public byte[] content() {
    return content.clone();
  }

  private static String contentTypeOf(String fileName, byte[] content) {
    String kind = imageKind(content);
    if (kind != null) {
      return "image/" + kind;
    }
    String name = fileName.toLowerCase(Locale.ROOT);
    if (name.endsWith(".csv")) {
      return "text/csv";
    }
    if (name.endsWith(".png")) {
      return "image/png";
    }
    if (name.endsWith(".jpg") || name.endsWith(".jpeg")) {
      return "image/jpeg";
    }
    if (name.endsWith(".webp")) {
      return "image/webp";
    }
    return "application/octet-stream";
  }

  /** {@code png}, {@code jpeg} or {@code webp} by the first bytes, or {@code null}. */
  private static String imageKind(byte[] b) {
    String head = new String(b, 0, Math.min(b.length, 12), StandardCharsets.ISO_8859_1);
    if (head.startsWith("\u0089PNG\r\n\u001a\n")) {
      return "png";
    }
    if (head.startsWith("ÿØÿ")) {
      return "jpeg";
    }
    if (head.length() == 12 && head.startsWith("RIFF") && head.endsWith("WEBP")) {
      return "webp";
    }
    return null;
  }
}
