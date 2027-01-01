/// usr/bin/env jbang "$0" "$@" ; exit $?
//REPOS mavencentral,jitpack
//DEPS com.github.debjitl45:brewpane:1.0.1


import java.util.List;

import io.javelit.core.Jt;

public class MultiSelectExample {

  record Product(String name, double price) {
  }

  private static final List<Product> PRODUCTS = List.of(new Product("Tea", 2.5),
                                                        new Product("Coffee", 3),
                                                        new Product("Cake", 4.5));

  public static void main(String[] args) {
    Jt.title("Multiselect").use();

    List<String> colors = Jt.multiselect("What are your favorite colors?", List.of("Green", "Yellow", "Red", "Blue"))
                            .value(List.of("Yellow", "Red"))
                            .use();
    Jt.text("You selected: " + colors).use();

    // the options can be any object: you get your own objects back
    List<Product> order = Jt.multiselect("Your order", PRODUCTS)
                            .formatFunction(p -> p.name() + " ($" + p.price() + ")")
                            .maxSelections(2)
                            .help("Two products at most")
                            .use();
    Jt.text("Total: $" + order.stream().mapToDouble(Product::price).sum()).use();

    List<String> tags = Jt.multiselect("Tags", List.of("java", "web"))
                          .acceptNewOptions(true)
                          .placeholder("Pick a tag or type a new one")
                          .use();
    Jt.text("Tags: " + tags).use();
  }
}
