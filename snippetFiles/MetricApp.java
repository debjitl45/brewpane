import io.javelit.core.Jt;

public class MetricApp {
  public static void main(String[] args) {
    var columns = Jt.columns(3).use();
    Jt.metric("Temperature", "70 °F").delta("1.2 °F").use(columns.col(0));
    Jt.metric("Wind", "9 mph").delta("-8%").use(columns.col(1));
    Jt.metric("Humidity", "86%").delta("4%").use(columns.col(2));
  }
}
