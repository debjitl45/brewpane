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
package io.javelit.components.layout;

import java.io.StringWriter;

import com.fasterxml.jackson.core.type.TypeReference;
import com.github.mustachejava.DefaultMustacheFactory;
import com.github.mustachejava.Mustache;
import com.github.mustachejava.MustacheFactory;
import io.javelit.core.JtComponent;
import io.javelit.core.JtComponentBuilder;
import io.javelit.core.JtContainer;
import io.javelit.core.JtRunnable;
import jakarta.annotation.Nonnull;

/**
 * A container that contains what a function adds to the app. The function can run again without the rest of the app.
 * <p>
 * Not implemented, compared to Streamlit: run_every (rerun the fragment every x seconds) and
 * st.rerun(scope="fragment").
 */
public final class FragmentComponent extends JtComponent<JtContainer> {

  private final JtRunnable content;

  private static final Mustache registerTemplate;
  private static final Mustache renderTemplate;

  static {
    final MustacheFactory mf = new DefaultMustacheFactory();
    registerTemplate = mf.compile("components/layout/FragmentComponent.register.html.mustache");
    renderTemplate = mf.compile("components/layout/FragmentComponent.render.html.mustache");
  }

  private FragmentComponent(final Builder builder) {
    // the currentValue is set when use() is called
    super(builder, null, null);
    this.content = builder.content;
  }

  public static class Builder extends JtComponentBuilder<JtContainer, FragmentComponent, Builder> {
    private final JtRunnable content;

    public Builder(final @Nonnull JtRunnable content) {
      this.content = content;
    }

    @Override
    public FragmentComponent build() {
      return new FragmentComponent(this);
    }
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
  protected TypeReference<JtContainer> getTypeReference() {
    return new TypeReference<>() {
    };
  }

  @Override
  protected void beforeUse(final @Nonnull JtContainer container) {
    this.currentValue = container.fragmentChild(getInternalKey());
  }

  @Override
  protected void afterUse(final @Nonnull JtContainer container) {
    runFragment(currentValue, content);
  }
}
