import io.javelit.core.Jt;
import io.javelit.core.JtContainer;

public class ProgressApp {
  public static void main(String[] args) throws InterruptedException {
    if (Jt.button("Start").use()) {
      JtContainer slot = Jt.empty().use();
      for (int percent = 0; percent <= 100; percent += 10) {
        Jt.progress(percent).text("Working... " + percent + "%").use(slot);
        Thread.sleep(200); // a part of the long task
      }
      Jt.success("Done").use(slot);
    }
  }
}
