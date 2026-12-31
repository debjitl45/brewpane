import java.util.List;

import io.javelit.core.Jt;

public class MultiSelectApp {
  public static void main(String[] args) {
    List<String> colors = Jt
        .multiselect("What are your favorite colors?", List.of("Green", "Yellow", "Red", "Blue"))
        .value(List.of("Yellow", "Red"))
        .use();

    Jt.text("You selected: " + colors).use();
  }
}
