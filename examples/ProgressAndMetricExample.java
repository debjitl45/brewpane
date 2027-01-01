/// usr/bin/env jbang "$0" "$@" ; exit $?
//REPOS mavencentral,jitpack
//DEPS com.github.debjitl45:brewpane:1.0.0


import io.javelit.components.data.MetricComponent.DeltaColor;
import io.javelit.core.Jt;
import io.javelit.core.JtContainer;

public class ProgressAndMetricExample {

  public static void main(String[] args) throws InterruptedException {
    Jt.title("Progress and metrics").use();

    var columns = Jt.columns(3).use();
    Jt.metric("Revenue", "€%,d".formatted(1_245_300)).delta("8%").border(true).use(columns.col(0));
    Jt.metric("Cost per order", 3.4).delta(-0.2).deltaColor(DeltaColor.INVERSE).border(true).use(columns.col(1));
    Jt.metric("Open tickets", 42).delta(3).deltaColor(DeltaColor.OFF).help("Since yesterday").border(true).use(columns.col(2));

    Jt.progress(0.35).text("**Disk space** 35%").use();
    Jt.progress(80).use();

    if (Jt.button("Start a long task").use()) {
      JtContainer slot = Jt.empty().use();
      for (int percent = 0; percent <= 100; percent += 5) {
        Jt.progress(percent).text("Working... " + percent + "%").use(slot);
        Thread.sleep(100);
      }
      Jt.success("Done").use(slot);
    }
  }
}
