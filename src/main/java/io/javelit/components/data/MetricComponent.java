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
package io.javelit.components.data;

import java.io.StringWriter;
import java.math.BigDecimal;
import java.util.Locale;

import com.fasterxml.jackson.core.type.TypeReference;
import com.github.mustachejava.DefaultMustacheFactory;
import com.github.mustachejava.Mustache;
import com.github.mustachejava.MustacheFactory;
import io.javelit.core.JtComponent;
import io.javelit.core.JtComponentBuilder;
import jakarta.annotation.Nonnull;
import jakarta.annotation.Nullable;
import org.intellij.lang.annotations.Language;

import static com.google.common.base.Preconditions.checkArgument;

public final class MetricComponent extends JtComponent<JtComponent.NONE> {

  /**
   * The meaning of the direction of the delta.
   */
  public enum DeltaColor {
    /** An increase is good: it is shown in green. A decrease is shown in red. */
    NORMAL,
    /** An increase is bad: it is shown in red. A decrease is shown in green. For instance, for a cost. */
    INVERSE,
    /** The delta is always shown in gray. */
    OFF
  }

  // the following fields are visible to the template engine
  final @Language("html") String label;
  final String value;
  final @Nullable String delta;
  final String deltaDirection;
  final String deltaTone;
  final @Nullable String help;
  final LabelVisibility labelVisibility;
  final boolean border;
  final String width;

  private static final Mustache registerTemplate;
  private static final Mustache renderTemplate;

  static {
    final MustacheFactory mf = new DefaultMustacheFactory();
    registerTemplate = mf.compile("components/data/MetricComponent.register.html.mustache");
    renderTemplate = mf.compile("components/data/MetricComponent.render.html.mustache");
  }

  // the chart_data and chart_type parameters of st.metric are not implemented
  public static class Builder extends JtComponentBuilder<NONE, MetricComponent, Builder> {
    private final @Language("markdown") @Nonnull String label;
    private final @Nonnull String value;
    private @Nullable String delta;
    private @Nonnull DeltaColor deltaColor = DeltaColor.NORMAL;
    private @Nullable String help;
    private @Nonnull LabelVisibility labelVisibility = LabelVisibility.VISIBLE;
    private boolean border;
    private String width = "stretch";

    public Builder(final @Language("markdown") @Nonnull String label, final @Nullable Object value) {
      checkArgument(!label.isBlank(), "Metric label cannot be null or empty");
      this.label = label;
      this.value = value == null ? "—" : textOf(value);
    }

    /**
     * How the metric changed. It is shown below the value, with an arrow. The arrow points down if the text starts with a
     * minus sign, else it points up. If this is {@code null} (default), no delta is displayed.
     */
    public Builder delta(final @Nullable String delta) {
      this.delta = delta;
      return this;
    }

    /**
     * How the metric changed. It is shown below the value, with an arrow. The arrow points down if the number is negative,
     * else it points up. If this is {@code null} (default), no delta is displayed.
     */
    public Builder delta(final @Nullable Number delta) {
      this.delta = delta == null ? null : textOf(delta);
      return this;
    }

    /**
     * Whether an increase is good news. The default is {@code NORMAL}: an increase is green and a decrease is red.
     * Use {@code INVERSE} if a decrease is good, for instance for a cost. Use {@code OFF} to always use gray.
     */
    public Builder deltaColor(final @Nonnull DeltaColor deltaColor) {
      this.deltaColor = deltaColor;
      return this;
    }

    /**
     * A tooltip that gets displayed next to the metric label. If this is {@code null} (default), no tooltip is displayed.
     */
    public Builder help(final @Nullable String help) {
      this.help = help;
      return this;
    }

    /**
     * The visibility of the label. The default is {@code VISIBLE}. If this is {@code HIDDEN}, an empty spacer is displayed
     * instead of the label, which helps to keep the metric aligned with other metrics. If this is {@code COLLAPSED}, no
     * label and no spacer are displayed.
     */
    public Builder labelVisibility(final @Nonnull LabelVisibility labelVisibility) {
      this.labelVisibility = labelVisibility;
      return this;
    }

    /**
     * Whether to show a border around the metric. The default is {@code false}.
     */
    public Builder border(final boolean border) {
      this.border = border;
      return this;
    }

    /**
     * The width of the element. This can be one of the following:
     * <ul>
     * <li>{@code stretch} (default): The width of the element matches the width of the parent container.</li>
     * <li>{@code content}: The width of the element matches the width of its content, but doesn't exceed the width of the parent container.</li>
     * <li>An integer specifying the width in pixels: The element has a fixed width. If the specified width is greater than the width of the parent container, the width of the element matches the width of the parent container.</li>
     * </ul>
     */
    public Builder width(final @Nonnull String width) {
      checkArgument("stretch".equals(width) || "content".equals(width) || width.matches("\\d+"),
                    "width must be 'stretch', 'content', or a pixel value (integer). Got: %s",
                    width);
      this.width = width;
      return this;
    }

    /**
     * The width of the element in pixels. The element will have a fixed width. If the specified width is greater than the width of the parent container, the width of the element matches the width of the parent container.
     */
    public Builder width(final int widthPixels) {
      if (widthPixels < 0) {
        throw new IllegalArgumentException("Width in pixels must be non-negative. Got: " + widthPixels);
      }
      this.width = String.valueOf(widthPixels);
      return this;
    }

    @Override
    public MetricComponent build() {
      return new MetricComponent(this);
    }

    private static String textOf(final @Nonnull Object value) {
      if ((value instanceof Double || value instanceof Float) && Double.isFinite(((Number) value).doubleValue())) {
        // String.valueOf(12345678.9) is 1.23456789E7
        return new BigDecimal(value.toString()).toPlainString();
      }
      return value.toString();
    }
  }

  private MetricComponent(final Builder builder) {
    super(builder, NONE.NONE_VALUE, null);
    this.label = markdownToHtml(builder.label, true);
    this.value = builder.value;
    this.delta = builder.delta == null || builder.delta.isBlank() ? null : builder.delta.trim();
    // − is the minus sign used by many number formats, it is not the same character as the hyphen
    final boolean isDecrease = delta != null && (delta.startsWith("-") || delta.startsWith("−"));
    this.deltaDirection = isDecrease ? "down" : "up";
    this.deltaTone = switch (builder.deltaColor) {
      case NORMAL -> isDecrease ? "bad" : "good";
      case INVERSE -> isDecrease ? "good" : "bad";
      case OFF -> DeltaColor.OFF.name().toLowerCase(Locale.ROOT);
    };
    this.help = builder.help;
    this.labelVisibility = builder.labelVisibility;
    this.border = builder.border;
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
  protected TypeReference<NONE> getTypeReference() {
    return new TypeReference<>() {
    };
  }
}
