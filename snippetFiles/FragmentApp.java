import java.time.LocalTime;

import io.javelit.core.Jt;

public class FragmentApp {
  public static void main(String[] args) throws InterruptedException {
    // imagine a slow query
    Thread.sleep(2000);
    Jt.text("Report loaded at " + LocalTime.now().withNano(0)).use();

    Jt.fragment(() -> {
      double percent = Jt.slider("Discount in %").max(50).use();
      Jt.text("Price: " + (200 - 2 * percent) + " €").use();
    }).use();

    Jt.button("Load the report again").use();
  }
}
