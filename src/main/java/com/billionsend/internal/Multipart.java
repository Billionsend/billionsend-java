package com.billionsend.internal;

import com.billionsend.FileUpload;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JsonNode;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.util.Map;
import java.util.UUID;

/**
 * Writes a {@code multipart/form-data} body: a {@link FileUpload} is a file part; text, numbers and
 * booleans are text fields as they are; anything else (a map, a list, an object) is a text field
 * encoded as JSON; {@code null} leaves the field out.
 */
final class Multipart {
  final String contentType;
  final byte[] body;

  private Multipart(String contentType, byte[] body) {
    this.contentType = contentType;
    this.body = body;
  }

  static Multipart of(Map<String, ?> form) {
    String boundary = "billionsend-" + UUID.randomUUID();
    ByteArrayOutputStream out = new ByteArrayOutputStream();
    for (Map.Entry<String, ?> field : form.entrySet()) {
      Object value = field.getValue();
      if (value == null) {
        continue;
      }
      String disposition =
          "--" + boundary + "\r\ncontent-disposition: form-data; name=\"" + quoted(field.getKey()) + "\"";
      if (value instanceof FileUpload) {
        FileUpload file = (FileUpload) value;
        write(out, disposition + "; filename=\"" + quoted(file.fileName()) + "\"\r\n");
        write(out, "content-type: " + file.contentType() + "\r\n\r\n");
        out.writeBytes(file.content());
      } else {
        write(out, disposition + "\r\n\r\n");
        write(out, text(field.getKey(), value));
      }
      write(out, "\r\n");
    }
    write(out, "--" + boundary + "--\r\n");
    return new Multipart("multipart/form-data; boundary=" + boundary, out.toByteArray());
  }

  private static String text(String name, Object value) {
    if (value instanceof byte[] || value instanceof Path || value instanceof File || value instanceof InputStream) {
      throw new IllegalArgumentException("Form field \"" + name + "\": pass a file as a FileUpload");
    }
    if (value instanceof CharSequence || value instanceof Number || value instanceof Boolean) {
      return value.toString();
    }
    if (value instanceof JsonNode && ((JsonNode) value).isValueNode()) {
      return ((JsonNode) value).asText();
    }
    try {
      return Json.MAPPER.writeValueAsString(value);
    } catch (JsonProcessingException e) {
      throw new IllegalArgumentException("Form field \"" + name + "\" cannot be written as JSON", e);
    }
  }

  /** A name between quotes: a quote or a line break cannot end it or its header line. */
  private static String quoted(String name) {
    return name.replace("\r", "%0D").replace("\n", "%0A").replace("\"", "%22");
  }

  private static void write(ByteArrayOutputStream out, String text) {
    out.writeBytes(text.getBytes(StandardCharsets.UTF_8));
  }
}
