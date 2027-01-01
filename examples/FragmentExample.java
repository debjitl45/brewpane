/// usr/bin/env jbang "$0" "$@" ; exit $?
//REPOS mavencentral,jitpack
//DEPS com.github.debjitl45:brewpane:1.0.1


import java.util.List;

import io.javelit.core.Jt;

public class FragmentExample {

  record Product(String name, int price) {
  }

  public static void main(String[] args) throws InterruptedException {
    Jt.title("Fragments").use();

    int runs = Jt.sessionState().computeInt("runs", (k, v) -> v == null ? 1 : v + 1);
    List<Product> products = loadProducts();
    Jt.markdown("The app ran **%s** times. Loading the products takes 2 seconds.".formatted(runs)).use();
    Jt.table(products).use();

    // a click in this part does not load the products again
    Jt.fragment(() -> {
      Jt.subheader("Calculator").use();
      Product product = Jt.selectbox("Product", products).formatFunction(Product::name).use();
      int quantity = Jt.numberInput("Quantity", Integer.class).minValue(1).maxValue(20).use();
      int total = product.price() * quantity;
      Jt.metric("Total", total + " €").use();

      if (Jt.button("Add to the cart").use()) {
        // the cart is outside the fragment: save the value, then run the whole app
        Jt.sessionState().computeInt("cart", (k, v) -> v == null ? total : v + total);
        Jt.rerun();
      }
    }).use();

    Jt.metric("Cart", Jt.sessionState().getInt("cart", 0) + " €").use(Jt.SIDEBAR);
  }

  private static List<Product> loadProducts() throws InterruptedException {
    Thread.sleep(2000);
    return List.of(new Product("Tea", 4), new Product("Coffee", 6), new Product("Cake", 9));
  }
}
