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
package io.javelit.components.status;

import java.io.StringWriter;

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

public final class ProgressComponent extends JtComponent<JtComponent.NONE> {

  // the following fields are visible to the template engine
  // between 0 and 100
  final double percent;
  final @Language("html") @Nullable String text;
  final String width;

  private static final Mustache registerTemplate;
  private static final Mustache renderTemplate;

  static {
    final MustacheFactory mf = new DefaultMustacheFactory();
    registerTemplate = mf.compile("components/status/ProgressComponent.register.html.mustache");
    renderTemplate = mf.compile("components/status/ProgressComponent.render.html.mustache");
  }

  public static class Builder extends JtComponentBuilder<NONE, ProgressComponent, Builder> {
    private final double percent;
    private @Language("markdown") @Nullable String text;
    private String width = "stretch";

    public Builder(final int percent) {
      checkArgument(percent >= 0 && percent <= 100,
                    "Progress must be between 0 and 100 when it is an integer. Got: %s",
                    percent);
      this.percent = percent;
    }

    public Builder(final double ratio) {
      // written this way to also reject NaN
      checkArgument(ratio >= 0.0 && ratio <= 1.0,
                    "Progress must be between 0.0 and 1.0 when it is a decimal number. Got: %s",
                    ratio);
      this.percent = ratio * 100;
    }

    /**
     * A message to display above the progress bar. Markdown is supported, see {@link io.javelit.core.Jt#markdown(String)} for more details.
     * If this is {@code null} (default), no message is displayed.
     */
    public Builder text(final @Language("markdown") @Nullable String text) {
      this.text = text;
      return this;
    }

    /**
     * The width of the element. This can be one of the following:
     * <ul>
     * <li>{@code stretch} (default): The width of the element matches the width of the parent container.</li>
     * <li>An integer specifying the width in pixels: The element has a fixed width. If the specified width is greater than the width of the parent container, the width of the element matches the width of the parent container.</li>
     * </ul>
     */
    public Builder width(final @Nonnull String width) {
      checkArgument("stretch".equals(width) || width.matches("\\d+"),
                    "width must be 'stretch' or a pixel value (integer). Got: %s",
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
    public ProgressComponent build() {
      return new ProgressComponent(this);
    }
  }

  private ProgressComponent(final Builder builder) {
    super(builder, NONE.NONE_VALUE, null);
    this.percent = builder.percent;
    this.text = markdownToHtml(builder.text, true);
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
