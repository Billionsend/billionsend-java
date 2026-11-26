package com.billionsend;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

/** What the client refuses or tidies before a request leaves. */
class GuardTest extends MockTestBase {
  @Test
  void refusesDotPathParameters() {
    for (String value : List.of(".", "..")) {
      BillionSendException error = assertThrows(BillionSendException.class, () -> client().emails().get(value));
      assertEquals("Path parameter \"id\" cannot be \"" + value + "\"", error.getMessage());
    }
    assertEquals(0, mock.hits.size());
    client().events().get("user.signed_up");
    assertEquals("/events/user.signed_up", mock.hits.get(0).rawPath);
  }

  @Test
  void refusesAHeaderValueHttpCannotCarryWithoutRepeatingIt() {
    for (String key : List.of("welcome/\u8ba2\u5355-1", "a\nb")) {
      BillionSendException error =
          assertThrows(
              BillionSendException.class,
              () -> client().emails().send(Map.of(), RequestOptions.builder().idempotencyKey(key).build()));
      assertEquals("invalid_header", error.getName());
      assertTrue(error.getMessage().contains("idempotency-key"), error.getMessage());
      assertFalse(error.getMessage().contains(key));
    }
    BillionSendException bad =
        assertThrows(BillionSendException.class, () -> builder().apiKey("bs_\u00e9").build().usage().get());
    assertEquals("invalid_header", bad.getName());
    assertFalse(bad.getMessage().contains("bs_"));
    assertEquals(0, mock.hits.size());
    assertTrue(sleeps.isEmpty());
  }

  @Test
  void readsAKeyWithoutTheWhitespaceAroundIt() {
    builder().apiKey("  " + API_KEY + "\n").build().usage().get();
    builder().apiKey(" \n").env(name -> name.equals("BILLIONSEND_API_KEY") ? API_KEY + "\n" : null).build().usage().get();
    for (int i = 0; i < 2; i++) {
      assertEquals("Bearer " + API_KEY, mock.hits.get(i).header("authorization"));
    }
    AuthenticationException none =
        assertThrows(AuthenticationException.class, () -> builder().apiKey("  ").build().usage().get());
    assertEquals("missing_api_key", none.getName());
    IllegalArgumentException control =
        assertThrows(IllegalArgumentException.class, () -> builder().apiKey("bs_a\nb").build());
    assertFalse(control.getMessage().contains("bs_"));
  }

  @Test
  void leavesOutAnEmptyListInTheQuery() {
    client().emails().metrics().get(Map.of("metrics", List.of(), "dimensions", new String[0], "granularity", "daily"));
    assertEquals(List.of("granularity"), List.copyOf(mock.hits.get(0).query.keySet()));
  }

  @Test
  void sendsNothingFromAnInterruptedThread() {
    Thread.currentThread().interrupt();
    assertThrows(BillionSendException.class, () -> client().domains().create(Map.of("name", "example.com")));
    assertTrue(Thread.interrupted());
    assertEquals(0, mock.hits.size());
  }
}
