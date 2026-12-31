import java.time.LocalDate;

import io.javelit.core.Jt;

public class RecordFormApp {

  enum Plan {
    FREE, PRO
  }

  record SignUp(String fullName, int age, LocalDate startDate, Plan plan, boolean newsletter) {
    SignUp {
      if (age < 18) {
        throw new IllegalArgumentException("You must be 18 or older.");
      }
    }
  }

  public static void main(String[] args) {
    SignUp signUp = Jt.form(SignUp.class).submitLabel("Sign up").use();

    if (signUp != null) {
      Jt.success("Welcome, " + signUp.fullName() + "!").use();
    }
  }
}
