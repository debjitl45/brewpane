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
package io.javelit.components.input;

import java.io.StringWriter;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Objects;
import java.util.function.Consumer;
import java.util.function.Function;

import com.fasterxml.jackson.core.type.TypeReference;
import com.github.mustachejava.DefaultMustacheFactory;
import com.github.mustachejava.Mustache;
import com.github.mustachejava.MustacheFactory;
import io.javelit.core.JtComponent;
import io.javelit.core.JtComponentBuilder;
import jakarta.annotation.Nonnull;
import jakarta.annotation.Nullable;
import org.intellij.lang.annotations.Language;
import org.jetbrains.annotations.NotNull;

import static com.google.common.base.Preconditions.checkArgument;

public final class MultiSelectComponent<T> extends JtComponent<List<T>> {

  // the following fields are visible to the template engine
  final @Language("html") String label;
  private final List<T> options;
  private final Function<T, String> formatFunction;
  final @Nullable Integer maxSelections;
  final @Nullable String placeholder;
  final @Nullable String help;
  final boolean disabled;
  final LabelVisibility labelVisibility;
  final boolean acceptNewOptions;
  final String width;

  private static final Mustache registerTemplate;
  private static final Mustache renderTemplate;

  static {
    final MustacheFactory mf = new DefaultMustacheFactory();
    registerTemplate = mf.compile("components/input/MultiSelectComponent.register.html.mustache");
    renderTemplate = mf.compile("components/input/MultiSelectComponent.render.html.mustache");
  }

  // args and kwargs of st.multiselect are not implemented
  public static class Builder<T> extends JtComponentBuilder<List<T>, MultiSelectComponent<T>, Builder<T>> {
    private final @Language("markdown") @Nonnull String label;
    private final @Nonnull List<T> options;
    private @Nonnull List<T> value = List.of();
    private @Nonnull Function<T, String> formatFunction = e -> Objects.toString(e, "null");
    private @Nullable Integer maxSelections;
    private @Nullable String placeholder;
    private @Nullable String help;
    private @Nullable Consumer<List<T>> onChange;
    private boolean disabled;
    private @Nonnull LabelVisibility labelVisibility = LabelVisibility.VISIBLE;
    private boolean acceptNewOptions;
    private String width = "stretch";

    public Builder(final @Language("markdown") @Nonnull String label, final @Nonnull List<T> options) {
      checkArgument(!label.isBlank(), "MultiSelect label cannot be null or empty");
      this.label = label;
      this.options = options;
    }

    /**
     * The options that are selected when the widget first renders. Each of them must be in the list of options.
     * Defaults to an empty selection.
     */
    public Builder<T> value(final @Nonnull List<T> value) {
      this.value = value;
      return this;
    }

    /**
     * Function to get the text to show for an option. It receives the option as an argument, and its output is shown as
     * plain text. This has no impact on the return value of the command.
     */
    public Builder<T> formatFunction(final @Nonnull Function<T, String> formatFunction) {
      this.formatFunction = formatFunction;
      return this;
    }

    /**
     * The max number of options that can be selected at the same time. If this is {@code null} (default), there is no limit.
     */
    public Builder<T> maxSelections(final @Nullable Integer maxSelections) {
      checkArgument(maxSelections == null || maxSelections > 0,
                    "maxSelections must be greater than 0. Got: %s",
                    maxSelections);
      this.maxSelections = maxSelections;
      return this;
    }

    /**
     * A string to display when no options are selected. If this is {@code null} (default), a text that depends on the
     * options and on {@code acceptNewOptions} is displayed.
     */
    public Builder<T> placeholder(final @Nullable String placeholder) {
      this.placeholder = placeholder;
      return this;
    }

    /**
     * A tooltip that gets displayed next to the widget label. If this is {@code null} (default), no tooltip is displayed.
     */
    public Builder<T> help(final @Nullable String help) {
      this.help = help;
      return this;
    }

    /**
     * An optional callback function invoked when the selection changes. It receives the new selection.
     */
    public Builder<T> onChange(final @Nullable Consumer<List<T>> onChange) {
      this.onChange = onChange;
      return this;
    }

    /**
     * Disables the widget if set to {@code true}.
     */
    public Builder<T> disabled(final boolean disabled) {
      this.disabled = disabled;
      return this;
    }

    /**
     * The visibility of the label. The default is {@code VISIBLE}. If this is {@code HIDDEN}, an empty spacer is displayed
     * instead of the label, which helps to keep the widget aligned with other widgets. If this is {@code COLLAPSED}, no
     * label and no spacer are displayed.
     */
    public Builder<T> labelVisibility(final @Nonnull LabelVisibility labelVisibility) {
      this.labelVisibility = labelVisibility;
      return this;
    }

    /**
     * Whether the user can add a value that is not in the options. The default is {@code false}.
     * This is only possible if the options are of type {@code String}. New values are added at the end of the selection.
     * They are not added to the options.
     */
    public Builder<T> acceptNewOptions(final boolean acceptNewOptions) {
      checkArgument(!acceptNewOptions || options.stream().allMatch(e -> e instanceof String),
                    "To enable acceptNewOptions, the options must all be of type String. Update the options or do not enable acceptNewOptions.");
      this.acceptNewOptions = acceptNewOptions;
      return this;
    }

    /**
     * The width of the element. This can be one of the following:
     * <ul>
     * <li>{@code stretch} (default): The width of the element matches the width of the parent container.</li>
     * <li>An integer specifying the width in pixels: The element has a fixed width. If the specified width is greater than the width of the parent container, the width of the element matches the width of the parent container.</li>
     * </ul>
     */
    public Builder<T> width(final @Nonnull String width) {
      checkArgument("stretch".equals(width) || width.matches("\\d+"),
                    "width must be 'stretch' or a pixel value (integer). Got: %s",
                    width);
      this.width = width;
      return this;
    }

    /**
     * The width of the element in pixels. The element will have a fixed width. If the specified width is greater than the width of the parent container, the width of the element matches the width of the parent container.
     */
    public Builder<T> width(final int widthPixels) {
      if (widthPixels < 0) {
        throw new IllegalArgumentException("Width in pixels must be non-negative. Got: " + widthPixels);
      }
      this.width = String.valueOf(widthPixels);
      return this;
    }

    @Override
    public MultiSelectComponent<T> build() {
      checkSelection(value, options, acceptNewOptions, maxSelections);
      return new MultiSelectComponent<>(this);
    }
  }

  private MultiSelectComponent(final Builder<T> builder) {
    super(builder, withoutDuplicates(builder.value), builder.onChange);
    this.label = markdownToHtml(builder.label, true);
    this.options = builder.options;
    this.formatFunction = builder.formatFunction;
    this.maxSelections = builder.maxSelections;
    this.placeholder = builder.placeholder;
    this.help = builder.help;
    this.disabled = builder.disabled;
    this.labelVisibility = builder.labelVisibility;
    this.acceptNewOptions = builder.acceptNewOptions;
    this.width = builder.width;
  }

  @Override
  protected String register() {
    final StringWriter writer = new StringWriter();
    registerTemplate.execute(writer, this);
    return writer.toString();
  }

  @Override
  protected String render() {
    final StringWriter writer = new StringWriter();
    renderTemplate.execute(writer, this);
    return writer.toString();
  }

  @Override
  protected TypeReference<List<T>> getTypeReference() {
    // not used to read the value coming from the browser - see convert
    return new TypeReference<>() {
    };
  }

  /**
   * The browser does not know the Java objects. It sends a list that contains the position of each selected option,
   * and a text for each option that was added by the user.
   */
  @Override
  @SuppressWarnings("unchecked")
  protected List<T> convert(final Object rawValue) {
    if (!(rawValue instanceof List<?> items)) {
      throw new IllegalArgumentException("Unsupported value sent by the multiselect frontend: " + rawValue);
    }
    final List<T> selection = new ArrayList<>(items.size());
    for (final Object item : items) {
      if (item instanceof Number position) {
        final int index = position.intValue();
        checkArgument(index >= 0 && index < options.size(),
                      "Index is %s. Index must be in the options list, which has %s elements. Invalid value sent by the multiselect frontend. Please reach out to support.",
                      index,
                      options.size());
        selection.add(options.get(index));
      } else if (item instanceof String text && acceptNewOptions && !text.isBlank()) {
        // this casting is safe - the builder ensures that when acceptNewOptions is true, the options are of type String
        selection.add((T) text.trim());
      } else {
        throw new IllegalArgumentException("Unsupported option sent by the multiselect frontend: " + item);
      }
    }
    return validate(selection);
  }

  @Override
  protected List<T> validate(final @Nullable List<T> value) {
    if (value == null) {
      return List.of();
    }
    checkSelection(value, options, acceptNewOptions, maxSelections);
    return withoutDuplicates(value);
  }

  /**
   * The options are objects of the app. A copy made with JSON could not be found in the options anymore.
   */
  @Override
  protected List<T> copyInitialValue(final List<T> value) {
    return value;
  }

  @Override
  protected boolean contentEquals(final @Nonnull JtComponent<?> other) {
    if (isLastFrontendUpdate() && getInternalKey().equals(other.getInternalKey())) {
      // the user just changed the selection: the browser already shows it - sending it again would close the options list
      return true;
    }
    return super.contentEquals(other);
  }

  // visible to the template engine
  String getOptionsJson() {
    return toJson(options.stream().map(formatFunction).toList());
  }

  // visible to the template engine - same format as the value sent by the browser, see convert
  String getSelectedJson() {
    return toJson(currentValue.stream().map(e -> {
      final int index = options.indexOf(e);
      return index == -1 ? e : (Object) index;
    }).toList());
  }

  private static <T> void checkSelection(final @Nonnull List<T> selection,
                                         final @Nonnull List<T> options,
                                         final boolean acceptNewOptions,
                                         final @Nullable Integer maxSelections) {
    if (!acceptNewOptions) {
      for (final T e : selection) {
        checkArgument(options.contains(e), "The selected value %s is not in the options.", e);
      }
    }
    checkArgument(maxSelections == null || selection.size() <= maxSelections,
                  "%s options are selected but maxSelections is %s.",
                  selection.size(),
                  maxSelections);
  }

  private static <T> List<@NotNull T> withoutDuplicates(final @Nonnull List<T> values) {
    // not using List.copyOf because it rejects null, and null can be an option
    return Collections.unmodifiableList(new ArrayList<>(new LinkedHashSet<>(values)));
  }
}
