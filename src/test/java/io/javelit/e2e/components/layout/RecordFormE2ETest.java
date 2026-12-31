/*
 * Copyright © 2025 Cyril de Catheu (cdecatheu@hey.com)
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *     http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */
package io.javelit.e2e.components.layout;

import java.time.LocalDate;
import java.util.List;

import com.microsoft.playwright.Locator;
import com.microsoft.playwright.Page;
import io.javelit.core.Jt;
import io.javelit.core.JtRunnable;
import io.javelit.e2e.helpers.PlaywrightUtils;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestInfo;

import static com.microsoft.playwright.assertions.PlaywrightAssertions.assertThat;
import static io.javelit.e2e.helpers.PlaywrightUtils.EXACT_MATCH;
import static io.javelit.e2e.helpers.PlaywrightUtils.WAIT_1_SEC_MAX;
import static io.javelit.e2e.helpers.PlaywrightUtils.WAIT_1_SEC_MAX_CLICK;
import static io.javelit.e2e.helpers.PlaywrightUtils.WAIT_5_SEC_MAX;

/**
 * End-to-end tests for forms made from a record.
 */
public class RecordFormE2ETest {

  enum Plan {
    FREE, PRO, FOR_TEAMS
  }

  enum Size {
    SMALL("< 10 people"), LARGE("10 people & more");

    private final String text;

    Size(String text) {
      this.text = text;
    }

    @Override
    public String toString() {
      return text;
    }
  }

  // private on purpose: this is how records are often declared in an app
  private record SignUp(String fullName, int age, LocalDate startDate, Plan plan, List<Plan> interests, boolean newsletter,
                        Double score) {
  }

  private record Account(String email, long id) {
    Account {
      if (!email.contains("@")) {
        throw new IllegalArgumentException("Not an email: " + email);
      }
    }
  }

  private static void submit(final Page page) {
    page.locator("jt-form-submit-button button").click(WAIT_1_SEC_MAX_CLICK);
  }

  private static void pick(final Page page, final String option) {
    page.locator("jt-selectbox .selectbox-control").click(WAIT_1_SEC_MAX_CLICK);
    page.locator("jt-selectbox .selectbox-option", new Page.LocatorOptions().setHasText(option)).click(WAIT_1_SEC_MAX_CLICK);
  }

  @Test
  void theFormGivesTheRecordOnceSubmitted(TestInfo testInfo) {
    final JtRunnable app = () -> {
      final SignUp signUp = Jt.form(SignUp.class).label("age", "Your age").submitLabel("Sign up").use();
      Jt.text("Result: " + signUp).use();
      Jt.button("Other").use();
    };

    PlaywrightUtils.runInBrowser(testInfo, app, page -> {
      assertThat(page.getByText("Result: null")).isVisible(WAIT_5_SEC_MAX);
      for (final String label : List.of("Full name", "Your age", "Start date", "Plan", "Interests", "Newsletter", "Score", "Sign up")) {
        assertThat(page.locator("jt-form").getByText(label, new Locator.GetByTextOptions().setExact(true)).first()).isVisible(WAIT_1_SEC_MAX);
      }

      final Locator name = page.locator("jt-text-input input");
      name.fill("Asha");
      name.press("Tab");
      final Locator age = page.locator("jt-number-input input").first();
      age.fill("30");
      age.press("Tab");
      pick(page, "For teams");
      page.locator("jt-multiselect input").click(WAIT_1_SEC_MAX_CLICK);
      page.locator("jt-multiselect .multiselect-option", new Page.LocatorOptions().setHasText("Pro")).click(WAIT_1_SEC_MAX_CLICK);
      page.locator("jt-multiselect input").press("Escape");
      page.locator("jt-checkbox .checkbox-visual").click(WAIT_1_SEC_MAX_CLICK);
      // nothing is sent to the app before the submit
      assertThat(page.getByText("Result: null")).isVisible(WAIT_1_SEC_MAX);

      submit(page);
      assertThat(page.getByText("Result: SignUp[fullName=Asha, age=30, startDate=%s, plan=FOR_TEAMS, interests=[PRO], newsletter=true, score=null]"
                                    .formatted(LocalDate.now()))).isVisible(WAIT_1_SEC_MAX);

      // like a button, the form gives its value only once
      page.getByText("Other", EXACT_MATCH).click(WAIT_1_SEC_MAX_CLICK);
      assertThat(page.getByText("Result: null")).isVisible(WAIT_1_SEC_MAX);
      assertThat(name).hasValue("Asha");
    });
  }

  @Test
  void theMessageOfTheRecordIsShownIfAValueIsWrong(TestInfo testInfo) {
    final JtRunnable app = () -> Jt.text("Result: " + Jt.form(Account.class).use()).use();

    PlaywrightUtils.runInBrowser(testInfo, app, page -> {
      final Locator email = page.locator("jt-text-input input");
      email.fill("<b>asha</b>");
      email.press("Tab");
      submit(page);
      // the text is shown as it was typed: it is not HTML
      assertThat(page.locator("jt-form jt-callout")).containsText("Not an email: <b>asha</b>");
      assertThat(page.getByText("Result: null")).isVisible(WAIT_1_SEC_MAX);

      email.fill("asha@example.com");
      email.press("Tab");
      submit(page);
      assertThat(page.getByText("Result: Account[email=asha@example.com, id=0]")).isVisible(WAIT_1_SEC_MAX);
      assertThat(page.locator("jt-form jt-callout")).hasCount(0);
    });
  }

  @Test
  void anExistingRecordCanBeEdited(TestInfo testInfo) {
    record Company(String name, Size size, LocalDate created, Integer employees) {
    }
    final Company existing = new Company("Acme", Size.LARGE, LocalDate.of(2020, 2, 29), 12);
    final JtRunnable app = () -> Jt.text("Result: " + Jt.form(Company.class).value(existing).use()).use();

    PlaywrightUtils.runInBrowser(testInfo, app, page -> {
      assertThat(page.locator("jt-text-input input")).hasValue("Acme");
      assertThat(page.locator("jt-selectbox .selectbox-value")).hasText("10 people & more");
      assertThat(page.locator("jt-number-input input")).hasValue("12");
      pick(page, "< 10 people");
      submit(page);
      assertThat(page.getByText("Result: Company[name=Acme, size=< 10 people, created=2020-02-29, employees=12]")).isVisible(WAIT_1_SEC_MAX);
    });
  }

  @Test
  void twoFormsForTheSameRecordNeedAKey(TestInfo testInfo) {
    final JtRunnable app = () -> {
      final Account first = Jt.form(Account.class).key("first").submitLabel("First").use();
      final Account second = Jt.form(Account.class).key("second").submitLabel("Second").use();
      Jt.text("Results: %s %s".formatted(first, second)).use();
      Jt.text("State: " + Jt.componentsState().get("second.email")).use();
    };

    PlaywrightUtils.runInBrowser(testInfo, app, page -> {
      final Locator email = page.locator("jt-text-input input").nth(1);
      email.fill("b@example.com");
      email.press("Tab");
      page.getByText("Second", EXACT_MATCH).click(WAIT_1_SEC_MAX_CLICK);
      assertThat(page.getByText("Results: null Account[email=b@example.com, id=0]")).isVisible(WAIT_1_SEC_MAX);
      assertThat(page.getByText("State: b@example.com")).isVisible(WAIT_1_SEC_MAX);
    });
  }

  @Test
  void theFormCanBeCleared(TestInfo testInfo) {
    final JtRunnable app = () -> Jt.text("Result: " + Jt.form(Account.class).clearOnSubmit(true).use(Jt.SIDEBAR)).use();

    PlaywrightUtils.runInBrowser(testInfo, app, page -> {
      final Locator email = page.locator("#sidebar-container jt-text-input input");
      email.fill("a@example.com");
      email.press("Tab");
      page.locator("jt-number-input input").fill("7");
      page.locator("jt-number-input input").press("Tab");
      submit(page);
      assertThat(page.getByText("Result: Account[email=a@example.com, id=7]")).isVisible(WAIT_1_SEC_MAX);
      assertThat(email).hasValue("");
      assertThat(page.locator("jt-number-input input")).hasValue("0");
    });
  }
}
