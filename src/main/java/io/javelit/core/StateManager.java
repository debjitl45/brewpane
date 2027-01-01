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
/* Modified for Brewpane by Debjit Karmakar. See the NOTICE file. */
package io.javelit.core;

import java.nio.charset.StandardCharsets;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import com.google.common.hash.HashFunction;
import com.google.common.hash.Hasher;
import com.google.common.hash.Hashing;
import io.javelit.components.layout.FormComponent;
import io.javelit.components.layout.FormSubmitButtonComponent;
import io.javelit.datastructure.TypedMap;
import jakarta.annotation.Nonnull;
import jakarta.annotation.Nullable;
import org.jetbrains.annotations.NotNull;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import static com.google.common.base.Preconditions.checkArgument;
import static com.google.common.base.Preconditions.checkState;
import static io.javelit.core.Server.SESSION_ID_QUERY_PARAM;

// no api here should ever be exposed
// users should use Jt
// components developers should use JtContainer and JtComponent
// it's ok to break methods and interfaces here as long as the ones above are not broken
final class StateManager {

  private static final Logger LOG = LoggerFactory.getLogger(StateManager.class);
  private static final HashFunction HF = Hashing.murmur3_128(31);

  private static class AppExecution {
    private final String sessionId;
    private final RenderServer renderServer;
    // {container_path: {component_internal_key: component_object}}
    // LinkedHashMap because the insertion order will correspond to the top to bottom order of the app script
    private final Map<JtContainer, LinkedHashMap<String, JtComponent<?>>> containerToComponents = new LinkedHashMap<>();
    // what the page shows in each container, compared to the previous run
    private final Map<JtContainer, ContainerDiff> containerToDiff = new LinkedHashMap<>();
    // containers and layouts that were sent to the frontend in this run. They are empty in the page, even if they had
    // elements in the previous run.
    private final Set<JtContainer> sentContainers = new HashSet<>();
    // whether something changed in the page since the beginning of this run
    private boolean pageChanged;

    // null if the whole app runs, else the fragment that runs alone
    private final @Nullable JtContainer onlyFragment;
    // If only a fragment runs: the rest of the app, as it was in the previous run. Else, it is empty.
    // This is separated from the components of this run, because the rest of the app must not be modified by this run.
    private final Map<JtContainer, LinkedHashMap<String, JtComponent<?>>> restOfApp = new LinkedHashMap<>();
    // the fragment that is running at the moment. null if the code that is running is not in a fragment
    private @Nullable JtContainer currentFragment;
    private final Map<JtContainer, Fragment> fragments = new HashMap<>();
    // {fragment: media that were registered by the fragment}. The key is MAIN for the media that are not in a fragment.
    private final Map<JtContainer, Set<String>> fragmentToMedia = new HashMap<>();

    private final HashMap<String, Integer> unusedComponents = new HashMap<>();
    // this is not the "current page" according to the URL - this is the currentPage for key context purpose
    // for instance
    // var page1 = Jt.navigation().use(); // currentPage is null
    // page.run() // inside the run, currentPage=page1 --> key context is different
    // Jt.text().use() // currentPage is back to null
    // this is used to implement: 1: key isolation by page  2: state persistence across pages when page is changed
    private JtPage executionPage;

    private AppExecution(final @Nonnull String sessionId,
                         final @Nonnull RenderServer renderServer,
                         final @Nullable JtContainer onlyFragment) {
      this.sessionId = sessionId;
      this.renderServer = renderServer;
      this.onlyFragment = onlyFragment;
      this.currentFragment = onlyFragment;
    }

    // whether this run is responsible for the content of the container
    private boolean covers(final @Nonnull JtContainer container) {
      return onlyFragment == null || container.equals(onlyFragment) || container.isInside(onlyFragment);
    }

    private Stream<LinkedHashMap<String, JtComponent<?>>> componentsOfWholeApp() {
      return Stream.concat(restOfApp.values().stream(), containerToComponents.values().stream());
    }

    /**
     * Keeps what the previous run did outside the fragment.
     */
    private void takeRestOfApp(final @Nonnull AppExecution previous) {
      previous.containerToComponents.forEach((container, components) -> {
        if (!covers(container)) {
          restOfApp.put(container, components);
        }
      });
      previous.fragments.forEach((container, fragment) -> {
        // the fragment that runs is still there: only the fragments that are inside will be created again
        if (!covers(container) || container.equals(onlyFragment)) {
          fragments.put(container, fragment);
        }
      });
      previous.fragmentToMedia.forEach((container, media) -> {
        if (!covers(container)) {
          fragmentToMedia.put(container, media);
        }
      });
      executionPage = previous.fragments.get(onlyFragment).page();
    }

    /**
     * To call at the end of the run. After this, this object describes the whole app, like after a run of the whole app.
     */
    private void addRestOfApp(final @Nonnull AppExecution previous) {
      containerToComponents.putAll(restOfApp);
      restOfApp.clear();
      previous.containerToDiff.forEach((container, diff) -> {
        if (!covers(container)) {
          containerToDiff.put(container, diff);
        }
      });
    }

    private ContainerDiff diffOf(final @Nonnull JtContainer container) {
      ContainerDiff diff = containerToDiff.get(container);
      if (diff == null) {
        final AppExecution lastExecution = LAST_EXECUTIONS.get(sessionId);
        final boolean emptyInPage = lastExecution == null || isNewInPage(container);
        diff = new ContainerDiff(emptyInPage ? List.of() : lastExecution.componentsIn(container));
        containerToDiff.put(container, diff);
      }
      return diff;
    }

    private List<JtComponent<?>> componentsIn(final @Nonnull JtContainer container) {
      final ContainerDiff diff = containerToDiff.get(container);
      return diff == null ? List.of() : diff.current();
    }

    private boolean isNewInPage(final @Nonnull JtContainer container) {
      return sentContainers.contains(container) || sentContainers.stream().anyMatch(container::isInside);
    }

    // the element that contains these containers was replaced in the page
    private void forgetContainersInside(final @Nonnull JtContainer container) {
      containerToComponents.keySet().removeIf(c -> c.isInside(container));
      containerToDiff.keySet().removeIf(c -> c.isInside(container));
      fragments.keySet().removeIf(c -> c.isInside(container));
    }
  }

  /**
   * @param page the page that contains the fragment, if any. It is part of the keys of the components.
   */
  private record Fragment(@Nonnull JtRunnable content, @Nullable JtPage page) {
  }

  /**
   * What to run after an update that comes from the frontend.
   *
   * @param fragment the fragment to run, or {@code null} to run the whole app
   */
  record Rerun(@Nullable JtContainer fragment) {
    static final Rerun WHOLE_APP = new Rerun(null);
  }

  private static final ThreadLocal<AppExecution> CURRENT_EXECUTION_IN_THREAD = new ThreadLocal<>();

  private static final Map<String, InternalSessionState> SESSIONS = new ConcurrentHashMap<>();
  // session id to last AppExecution
  private static final Map<String, AppExecution> LAST_EXECUTIONS = new ConcurrentHashMap<>();
  // the cache is shared by all sessions
  private static final TypedMap CACHE = new TypedMap(new ConcurrentHashMap<>());

  enum ExecutionStatus {
    BEGIN,
    RUNNING, // can be used to provide a hearbeat for very long runs - not used for the moment
    END
  }

  interface RenderServer {
    /**
     * In the container, at the position {@code index}: remove {@code remove} elements, then insert {@code renderHtml}.
     * If {@code renderHtml} is {@code null}, nothing is inserted. The element that is now at the position {@code index},
     * if there is one, is up to date.
     */
    void send(final @Nonnull String sessionId,
              final @Nullable String renderHtml,
              final @Nullable String registrationHtml,
              @Nonnull JtContainer container,
              final int index,
              final int remove);

    /**
     * The page is about to change. The elements at these positions and after come from the previous run, and may be out of
     * date until the current run reaches them.
     */
    void sendOutdated(final @Nonnull String sessionId, final @Nonnull Map<JtContainer, Integer> containerToFirstIndex);

    void sendStatus(final @Nonnull String sessionId, final @Nonnull ExecutionStatus executionStatus,
                    final @Nullable Map<String, Integer> unusedComponents);
  }

  private StateManager() {
  }

  static InternalSessionState getCurrentSession() {
    final String currentSessionId = CURRENT_EXECUTION_IN_THREAD.get().sessionId;
    if (currentSessionId == null) {
      throw new IllegalStateException(
          "Javelit Jt. methods must be called within an execution context");
    }
    return SESSIONS.get(currentSessionId);
  }

  // must run on the same thread as the handler (it is the case) for CURRENT_EXECUTION_IN_THREAD.remove() to be correct
  static void clearSession(String sessionId) {
    SESSIONS.remove(sessionId);
    LAST_EXECUTIONS.remove(sessionId);
    CURRENT_EXECUTION_IN_THREAD.remove();
  }


  static void handleUserCodeComponentUpdate(@NotNull String userKey, @Nullable Object value) {
    final AppExecution currentExecution = CURRENT_EXECUTION_IN_THREAD.get();
    checkState(currentExecution != null, "No active execution context. Please reach out to support.");
    final InternalSessionState session = StateManager.getCurrentSession();
    // Check if component has already been rendered in current execution
    final String internalKey = session.getInternalKeyFromUserKey(userKey);
    checkArgument(internalKey != null,
                  "No component with key %s exists in current page context. Make sure the component has been rendered with .key(\"%s\") at least once before trying to update its value.",
                  userKey,
                  userKey);
    boolean componentAlreadyUsedInRun = currentExecution.containerToComponents
        .values()
        .stream()
        .anyMatch(components -> components.containsKey(internalKey));
    checkArgument(!componentAlreadyUsedInRun,
                  """
                      Cannot update the value of component with key `%s`. The component has already been rendered in the current run. \s
                      Component state updates must happen before the component is rendered with .use(). \s
                      Consider moving Jt.updateComponentState(...) to before the component's .use() call, or use a button/callback to update on the next run. \s
                      See https://docs.javelit.io/develop/concepts/design/buttons#buttons-to-modify-or-reset-other-widgets
                      """,
                  userKey);
    final AppExecution lastExecution = LAST_EXECUTIONS.get(currentExecution.sessionId);
    checkState(lastExecution != null, "Implementation error. Please reach out to support.");
    JtComponent c = findIn(lastExecution, internalKey);
    Object safeValue = c.validate(value);

    session.updateComponentsStateFromApp(internalKey, safeValue);
  }

  /**
   * Handles frontend component updates and returns what should be re-run. Returns {@code null} if there is nothing to run.
   */
  static @Nullable Rerun handleComponentUpdate(final String sessionId,
                                               final String componentKey,
                                               final Object updatedValue) {
    // find the component and its container
    final InternalSessionState session = SESSIONS.get(sessionId);
    checkState(session != null, "No session with id %s. Implementation error ?", sessionId);
    final AppExecution lastExecution = LAST_EXECUTIONS.get(sessionId);
    checkState(lastExecution != null,
               "Received an update from session %s but there wasn't any previous run in this session. Try to refresh the page.",
               sessionId);
    JtComponent<?> component = null;
    JtContainer componentContainer = null;
    for (final Map.Entry<JtContainer, LinkedHashMap<String, JtComponent<?>>> entry : lastExecution.containerToComponents.entrySet()) {
      if (entry.getValue().containsKey(componentKey)) {
        component = entry.getValue().get(componentKey);
        componentContainer = entry.getKey();
        break;
      }
    }
    checkState(component != null,
               "Received update for unknown component %s. Try to refresh the page.",
               componentKey);
    checkState(componentContainer != null, "Implementation error. Please reach out to support.");
    final String parentFormComponentKey = componentContainer.getParentFormComponentKey();


    final JtContainer fragment = componentContainer.getFragment();
    final Rerun rerun = fragment == null ? Rerun.WHOLE_APP : new Rerun(fragment);

    // handle special case of form button component
    if (component instanceof FormSubmitButtonComponent && Boolean.TRUE.equals(updatedValue)) {
      checkState(parentFormComponentKey != null, "FormSubmitButton must be inside a form container");
      final Map<String, Object> pendingInFormComponentStates = session
          .pendingInFormComponentsState()
          .get(parentFormComponentKey);
      if (pendingInFormComponentStates != null) {
        session.updateAllComponentsState(pendingInFormComponentStates);

        // check if the form has clearOnSubmit enabled and act accordingly - Note: data struct manipulation is a bit heavy but won't optimize for the moment
        final FormComponent formComponent = (FormComponent) findIn(lastExecution, parentFormComponentKey);
        checkState(formComponent != null, "Form component not found for key %s", parentFormComponentKey);
        if (formComponent.isClearOnSubmit()) {
          session.formComponentsToReset().addAll(pendingInFormComponentStates.keySet());
        }

        pendingInFormComponentStates.clear();
      }
      session.updateComponentsState(componentKey, updatedValue);
      registerCallback(sessionId, componentKey);
      return rerun;
    }
    // handle special case of component inside a form
    if (parentFormComponentKey != null) {
      if (component.returnValueIsAState()) {
        session.pendingInFormComponentsState()
               .computeIfAbsent(parentFormComponentKey, e -> new LinkedHashMap<>())
               .put(componentKey, component.convert(updatedValue));
      }
      return null;
    }
    // handle normal case
    final Object convertedValue = component.convert(updatedValue);
    if (component.pageShowsValueOfUser()) {
      // the last run is compared to the next run to find what to draw again
      component.setCurrentValue(convertedValue);
    }
    if (Objects.equals(convertedValue, updatedValue)) {
      session.updateComponentsState(componentKey, convertedValue);
    } else if (Objects.equals(convertedValue, session.getComponentState(componentKey))) {
      // For instance: the maximum is 100, the value was 100, and the user typed 500. The state does not change, but the
      // browser must stop to show 500.
      session.updateComponentsStateWithModifiedValue(componentKey, convertedValue);
    } else {
      session.updateComponentsState(componentKey, convertedValue);
    }
    registerCallback(sessionId, componentKey);
    return rerun;
  }

  static boolean isLastFrontendUpdate(final @Nonnull String componentKey) {
    final AppExecution currentExecution = CURRENT_EXECUTION_IN_THREAD.get();
    checkState(currentExecution != null, "No active execution context.");
    final InternalSessionState session = SESSIONS.get(currentExecution.sessionId);
    return componentKey.equals(session.getLastFrontendUpdate());
  }

  static TypedMap getCache() {
    return CACHE;
  }

  static void setPageContext(final @Nonnull JtPage page) {
    final AppExecution currentExecution = CURRENT_EXECUTION_IN_THREAD.get();
    checkState(currentExecution != null, "No active execution context. Please reach out to support.");
    final InternalSessionState session = getCurrentSession();

    // Get previous page to check if we need to clear its state
    final JtPage previousPage = session.getLastExecutionPage();

    // If previous page had noPersistWhenLeft flag and we're switching to a different page, clear its state
    if (previousPage != null
        && previousPage.isNoPersistWhenLeft()
        // urlPath diff should be enough and will be simpler to understand/debug than equals until the code stabilizes
        && // urlPath diff should be enough and will be simpler to understand/debug than equals until the code stabilizes
        !previousPage.urlPath().equals(page.urlPath())) {
      LOG.debug("Clearing state for page {} with noPersistWhenLeft", previousPage.urlPath());
      final String prefixToClear = prefixOf(previousPage);
      session.removeAllComponentsWithPrefix(prefixToClear);
    }

    // Set new page context
    currentExecution.executionPage = page;
  }

  static void clearPageContext() {
    final AppExecution currentExecution = CURRENT_EXECUTION_IN_THREAD.get();
    checkState(currentExecution != null, "No active execution context.");
    // could happen for legit edge case but throwing for the moment to catch implementation errors
    if (currentExecution.executionPage != null) {
      getCurrentSession().setLastExecutionPage(currentExecution.executionPage);
      currentExecution.executionPage = null;
    } else {
      LOG.warn(
          "No current execution page. This should only happen if an error happened upstream in setPageContext.");
    }
  }

  static String pagePrefix() {
    final AppExecution currentExecution = CURRENT_EXECUTION_IN_THREAD.get();
    if (currentExecution == null || currentExecution.executionPage == null) {
      return "";
    }
    return prefixOf(currentExecution.executionPage);
  }

  private static String prefixOf(final @Nonnull JtPage page) {
    // '#' ends the path in a URL, so the prefix of a page cannot match the keys of the pages below it.
    // With '/', clearing /shop would also clear /shop/cart.
    return page.urlPath() + "#";
  }

  static void registerCallback(final String sessionId, final String componentKey) {
    SESSIONS.get(sessionId).setCallbackComponentKey(componentKey);
  }

  static @Nonnull String registerMedia(final MediaEntry mediaEntry) {
    final AppExecution currentExecution = CURRENT_EXECUTION_IN_THREAD.get();
    checkState(currentExecution != null, "No active execution context. Please reach out to support.");
    final InternalSessionState sessionState = SESSIONS.get(currentExecution.sessionId);
    final Hasher hasher = HF.newHasher().putBytes(mediaEntry.bytes());
    if (mediaEntry.format() != null) {
      hasher.putString(mediaEntry.format(), StandardCharsets.UTF_8);
    }
    final String hash = hasher.hash().toString();
    sessionState.getMedia().put(hash, mediaEntry);
    currentExecution.fragmentToMedia.computeIfAbsent(currentExecution.currentFragment == null ?
                                                         JtContainer.MAIN :
                                                         currentExecution.currentFragment, k -> new HashSet<>())
                                    .add(hash);

    // /_/media/{hash}?sid={sessionId}
    return Server.MEDIA_PATH + hash + "?" + SESSION_ID_QUERY_PARAM + "=" + currentExecution.sessionId;
  }

  static @Nullable MediaEntry getMedia(final String sessionId, final String hash) {
    final InternalSessionState sessionState = SESSIONS.get(sessionId);
    // we don't throw if the session is not found - we return null, and let the server return a 404 (for security purpose)
    if (sessionState == null) {
      return null;
    }
    return sessionState.getMedia().get(hash);
  }

  /**
   * Usage:
   * - beginExecution
   * - run the user app - it will call addComponent (done via Jt methods)
   * - endExecution
   */
  // Contract: CURRENT_EXECUTION_IN_THREAD value will always be set properly, except if the CURRENT_EXECUTION_IN_THREAD already has a value, which would correspond to an incorrect implementation of the endExecution method
  static void beginExecution(final String sessionId, final RenderServer renderServer) {
    beginExecution(sessionId, renderServer, null);
  }

  /**
   * Same as {@link #beginExecution(String, RenderServer)}, to only run a fragment. The rest of the app does not change.
   *
   * @param onlyFragment the fragment to run - see {@link #contentOf}. If {@code null}, the whole app runs.
   */
  static void beginExecution(final String sessionId,
                             final RenderServer renderServer,
                             final @Nullable JtContainer onlyFragment) {
    checkState(CURRENT_EXECUTION_IN_THREAD.get() == null,
               "Attempting to get a context without having removed the previous one. Application is in a bad state. Please reach out to support.");
    final AppExecution execution = new AppExecution(sessionId, renderServer, onlyFragment);
    if (onlyFragment != null) {
      execution.takeRestOfApp(LAST_EXECUTIONS.get(sessionId));
    }
    CURRENT_EXECUTION_IN_THREAD.set(execution);
    execution.renderServer.sendStatus(sessionId, ExecutionStatus.BEGIN, null);

    final InternalSessionState internalSessionState = SESSIONS.computeIfAbsent(sessionId,
                                                                               k -> new InternalSessionState());

    // clean-up media - does not happen in endExecution because media need to be available between executions
    // if only a fragment runs, the media of the rest of the app are still necessary
    final Set<String> mediaToKeep = execution.fragmentToMedia.values()
                                                             .stream()
                                                             .flatMap(Set::stream)
                                                             .collect(Collectors.toSet());
    internalSessionState.getMedia().keySet().retainAll(mediaToKeep);

    // run callback before everything else
    final String callbackComponentKey = internalSessionState.getCallbackComponentKey();
    internalSessionState.setCallbackComponentKey(null);
    if (callbackComponentKey != null) {
      final JtComponent<?> jtComponent = LAST_EXECUTIONS.get(sessionId)
          .containerToComponents
          .values().stream()
          .filter(components -> components.containsKey(callbackComponentKey))
          .findAny()// there should be only one anyway
          .map(components -> components.get(callbackComponentKey))
          .orElse(null);
      if (jtComponent == null) {
        LOG.warn("Failed to run callback method. Component with key {} not found. " + "To ensure the key of a component is not changed when the component is edited or mutated, pass a key parameter. " + "This issue is caused by the hot reload and will not happen when the app is deployed, so you may ignore this warning.",
                 callbackComponentKey);
      } else {
        jtComponent.executeCallback();
      }
    }
  }

  /**
   * Returns the function of the fragment, or {@code null} if the fragment is not in the app anymore.
   */
  static @Nullable JtRunnable contentOf(final @Nonnull String sessionId, final @Nonnull JtContainer fragment) {
    final AppExecution lastExecution = LAST_EXECUTIONS.get(sessionId);
    final Fragment found = lastExecution == null ? null : lastExecution.fragments.get(fragment);
    return found == null ? null : found.content();
  }

  /**
   * Runs the function of a fragment as a part of the current run, and remembers it to be able to run it alone later.
   */
  static void runFragment(final @Nonnull JtContainer fragment, final @Nonnull JtRunnable content) {
    final AppExecution currentExecution = CURRENT_EXECUTION_IN_THREAD.get();
    checkState(currentExecution != null, "No active execution context. Please reach out to support.");
    currentExecution.fragments.put(fragment, new Fragment(content, currentExecution.executionPage));
    final JtContainer outerFragment = currentExecution.currentFragment;
    currentExecution.currentFragment = fragment;
    try {
      content.run();
    } catch (RuntimeException e) {
      throw e;
    } catch (Exception e) {
      throw new RuntimeException(e);
    } finally {
      currentExecution.currentFragment = outerFragment;
    }
  }

  /**
   * Returns the container to use when the developer does not give one.
   */
  static @Nonnull JtContainer defaultContainer(final @Nonnull JtContainer containerOfComponent) {
    final AppExecution currentExecution = CURRENT_EXECUTION_IN_THREAD.get();
    final boolean useFragment = currentExecution != null
                                && currentExecution.currentFragment != null
                                && containerOfComponent.equals(JtContainer.MAIN);
    return useFragment ? currentExecution.currentFragment : containerOfComponent;
  }

  // An element must be created by the function of its fragment. If not, it would be lost or added twice when only the
  // fragment runs.
  private static void checkIsInCurrentFragment(final @Nonnull AppExecution currentExecution,
                                               final @Nonnull JtContainer container) {
    if (Objects.equals(container.getFragment(), currentExecution.currentFragment)) {
      return;
    }
    if (currentExecution.currentFragment != null) {
      throw new IllegalArgumentException(
          "The code of a fragment can only add elements to its own fragment. Remove the container in .use(...), or use a container that is created inside the fragment. Container: " + container);
    }
    throw new IllegalArgumentException(
        "Only the code of a fragment can add elements to this fragment. Put this element in the function that is passed to Jt.fragment(...). Container: " + container);
  }

  /**
   * Usage:
   * - beginExecution
   * - run the user app - it will call addComponent (done via Jt methods)
   * - endExecution
   * Return if the component was added successfully. Else throw.
   */
  static void addComponent(final @Nonnull JtComponent<?> component, final @Nonnull JtContainer container) {
    final AppExecution currentExecution = CURRENT_EXECUTION_IN_THREAD.get();
    checkState(currentExecution != null, "No active execution context. Please reach out to support.");

    checkIsInCurrentFragment(currentExecution, container);

    if (component.requiresUniqueKey()) {
      if (currentExecution
          .componentsOfWholeApp()
          .anyMatch(components -> components.containsKey(component.getInternalKey()))) {
        // a component with the same id was already registered while running the app top to bottom
        throw DuplicateWidgetIDException.forDuplicateInternalKey(component);
      }
      if (component.getUserKey() != null && currentExecution
          .componentsOfWholeApp()
          .anyMatch(components ->
                        components
                            .values()
                            .stream()
                            .anyMatch(c -> component.getUserKey().equals(c.getUserKey()))
          )) {
        throw DuplicateWidgetIDException.forDuplicateUserKey(component);
      }
    }

    final LinkedHashMap<String, JtComponent<?>> componentsMap = currentExecution
        .containerToComponents
        .computeIfAbsent(container, k -> new LinkedHashMap<>());
    if (container.isInPlace()) {
      componentsMap.clear();
    }
    componentsMap.put(component.getInternalKey(), component);

    // Restore state from session if available
    final InternalSessionState session = getCurrentSession();
    if (!NavigationComponent.UNIQUE_NAVIGATION_COMPONENT_KEY.equals(component.getInternalKey())) {
      final Object state = session.getComponentState(component.getInternalKey());
      if (state != null) {
        component.setCurrentValue(state);
      }
      if (component.returnValueIsAState()) {
        // put the current value in the widget states such that rows below this component have access to its state directly after it's added for the first time
        // and the user visible componentsState map is up to date
        session.upsertComponentsState(component);
      }
    } else {
      // navigation component is responsible for managing its own state through url context
      // also it may contain references to other classes that may be hot-reloaded, and the information of hot-reload is not available, hence getting the previous value would NEVER be correct
      // SO:
      // we never get the old value from the current state (component.setCurrentValue(state); above) ...
      // we expect the NavigationComponent to get its currentValue on its own based on urlContext --> see NavigationComponent constructor
      // ...but we still put the current value in the widget states such that it's available like any other component state
      session.upsertComponentsState(component);
    }


    // only send what changed
    final ContainerDiff diff = currentExecution.diffOf(container);
    final boolean refresh = session.componentsToRefresh().remove(component.getInternalKey());
    final ContainerDiff.Splice splice;
    if (container.isInPlace()) {
      splice = diff.addAlone(component, refresh);
      if (!splice.changesNothing()) {
        currentExecution.forgetContainersInside(container);
      }
    } else {
      splice = diff.add(component, refresh);
    }
    if (splice.changesNothing() && !currentExecution.pageChanged) {
      return;
    }
    if (!currentExecution.pageChanged) {
      currentExecution.pageChanged = true;
      sendOutdated(currentExecution, container, splice.index());
    }
    if (!splice.insert()) {
      // the element is up to date - remove what was before, if necessary
      currentExecution.renderServer.send(currentExecution.sessionId,
                                         null,
                                         null,
                                         container,
                                         splice.index(),
                                         splice.remove());
      return;
    }

    final Set<String> registeredInFrontend = session.getRegisteredInFrontend();
    final String frontendRegistrationKey = component.frontendRegistrationKey();
    currentExecution.renderServer.send(currentExecution.sessionId,
                                       component.render(),
                                       registeredInFrontend.contains(frontendRegistrationKey) ?
                                           null :
                                           component.register(),
                                       container,
                                       splice.index(),
                                       splice.remove());
    // assume that if send does not throw, the message was well received by the frontend and the component was registered properly
    registeredInFrontend.add(frontendRegistrationKey);
    final JtContainer ownContainer = containerOf(component);
    if (ownContainer != null) {
      currentExecution.sentContainers.add(ownContainer);
    }
  }

  // tell the frontend which elements were not reached yet by the current run
  private static void sendOutdated(final @Nonnull AppExecution currentExecution,
                                   final @Nonnull JtContainer changedContainer,
                                   final int changedIndex) {
    final AppExecution lastExecution = LAST_EXECUTIONS.get(currentExecution.sessionId);
    if (lastExecution == null) {
      return;
    }
    final Map<JtContainer, Integer> containerToFirstIndex = new LinkedHashMap<>();
    lastExecution.containerToDiff.forEach((container, lastDiff) -> {
      if (!currentExecution.covers(container)) {
        return;
      }
      final int firstIndex = container.equals(changedContainer) ?
          changedIndex :
          currentExecution.componentsIn(container).size();
      if (firstIndex < lastDiff.current().size()) {
        containerToFirstIndex.put(container, firstIndex);
      }
    });
    if (!containerToFirstIndex.isEmpty()) {
      currentExecution.renderServer.sendOutdated(currentExecution.sessionId, containerToFirstIndex);
    }
  }

  // the container that is created by the component, if it is a container or a layout. The columns of a layout are inside
  // the container of the layout.
  private static @Nullable JtContainer containerOf(final @Nonnull JtComponent<?> component) {
    final Object value = component.returnValue();
    if (value instanceof JtContainer container) {
      return container;
    }
    return value instanceof JtLayout layout ? layout.layoutContainer() : null;
  }

  /**
   * Usage:
   * - beginExecution
   * - run the user app - it will call addComponent (done via Jt methods)
   * - endExecution
   */
  // Contract: CURRENT_EXECUTION_IN_THREAD value will always be removed properly, even if something else fails
  static void endExecution() {
    try {
      final AppExecution currentExecution = CURRENT_EXECUTION_IN_THREAD.get();
      checkState(currentExecution != null, "No active execution context. Please reach out to support.");
      final AppExecution previousExecution = LAST_EXECUTIONS.get(currentExecution.sessionId);
      // remove the elements that are not in the app anymore
      if (previousExecution != null) {
        final Set<JtContainer> containersInPage = new HashSet<>();
        // the containers of a layout, for instance its columns, are the direct children of these containers
        final Set<JtContainer> layoutsInPage = new HashSet<>();
        for (final ContainerDiff diff : currentExecution.containerToDiff.values()) {
          for (final JtComponent<?> component : diff.current()) {
            if (component.returnValue() instanceof JtContainer container) {
              containersInPage.add(container);
            } else if (component.returnValue() instanceof JtLayout layout) {
              layoutsInPage.add(layout.layoutContainer());
            }
          }
        }
        for (final JtContainer container : previousExecution.containerToDiff.keySet()) {
          if (!currentExecution.covers(container)) {
            continue;
          }
          final boolean isInPage = container.parent() == null
                                   || container.equals(currentExecution.onlyFragment)
                                   || containersInPage.contains(container)
                                   || layoutsInPage.contains(container.parent());
          if (!isInPage) {
            // nothing to do: the element that contains this container was removed
            continue;
          }
          final ContainerDiff.Splice splice = currentExecution.diffOf(container).finish();
          if (!splice.changesNothing()) {
            currentExecution.renderServer.send(currentExecution.sessionId,
                                               null,
                                               null,
                                               container,
                                               splice.index(),
                                               splice.remove());
          }
        }
      }

      final InternalSessionState session = SESSIONS.get(currentExecution.sessionId);
      final Set<String> resetComponents = new HashSet<>();
      for (final Map.Entry<JtContainer, LinkedHashMap<String, JtComponent<?>>> e : currentExecution.containerToComponents.entrySet()) {
        final JtContainer container = e.getKey();
        final LinkedHashMap<String, JtComponent<?>> currentComponents = e.getValue();
        // reset and save components state
        for (final Map.Entry<String, JtComponent<?>> entry : currentComponents.entrySet()) {
          final JtComponent<?> component = entry.getValue();
          component.resetIfNeeded();
          if (component.returnValueIsAState()) {
            checkState(entry.getKey().equals(component.getInternalKey()),
                       "Implementation error. Please reach out to support"); // used to find bug quickly during state rewrite
            session.upsertComponentsState(component);
          }
        }

        // clear form to default values
        if (!session.formComponentsToReset().isEmpty() && container.getParentFormComponentKey() != null) {
          final List<JtComponent<?>> componentsInPage = currentExecution.componentsIn(container);
          for (int i = 0; i < componentsInPage.size(); i++) {
            final JtComponent<?> component = componentsInPage.get(i);
            if (session.formComponentsToReset().contains(component.getInternalKey())) {
              component.resetToInitialValue();
              session.upsertComponentsState(component);
              // registrationHtml is never necessary here - skipping the check/update of the registeredInFrontend Set
              currentExecution.renderServer.send(currentExecution.sessionId, component.render(), null, container, i, 1);
              resetComponents.add(component.getInternalKey());
            }
          }
        }
      }
      // a form can have several containers, for instance columns - so only do this once all containers were visited
      session.formComponentsToReset().removeAll(resetComponents);

      if (previousExecution != null) {
        // remove component states from session state if:
        //   (component was not present in the current execution) AND (component does not have a user key OR component has flag noPersist)
        final Set<String> componentsUsedInExecutionKeys = new HashSet<>();
        for (final Map<String, JtComponent<?>> m : currentExecution.containerToComponents.values()) {
          componentsUsedInExecutionKeys.addAll(m.keySet());
        }
        for (final Map.Entry<JtContainer, LinkedHashMap<String, JtComponent<?>>> e : previousExecution.containerToComponents.entrySet()) {
          if (!currentExecution.covers(e.getKey())) {
            continue;
          }
          // remove components state for components that:
          e.getValue()
           .values()
           .stream()
           // component was not present in the current execution
           .filter(c -> !componentsUsedInExecutionKeys.contains(c.getInternalKey()))
           // component does not have a user key OR component has flag noPersist
           .filter(c -> c.getUserKey() == null || c.isNoPersist())
           .map(JtComponent::getInternalKey)
           .forEach(session::removeComponentState);
        }
      }

      if (currentExecution.onlyFragment != null) {
        currentExecution.addRestOfApp(previousExecution);
      }
      LAST_EXECUTIONS.put(currentExecution.sessionId, currentExecution);
      currentExecution.renderServer.sendStatus(currentExecution.sessionId,
                                               ExecutionStatus.END,
                                               currentExecution.unusedComponents);
    } catch (Exception e) {
      LOG.error(
          "Failed to end execution properly. A reload of the app may be necessary. If this happens multiple times, please reach out to support.",
          e);
    } finally {
      CURRENT_EXECUTION_IN_THREAD.remove();
    }
  }

  static void setUrlContext(final @Nonnull String sessionId,
                            final @Nonnull UrlContext urlContext) {
    final InternalSessionState session = SESSIONS.computeIfAbsent(sessionId, k -> new InternalSessionState());
    session.setUrlContext(urlContext);
    session.removeComponentState(JtComponent.UNIQUE_NAVIGATION_COMPONENT_KEY);
  }

  // this feature is named "clear cache" in the frontend but it clears the cache and the state of this session
  // it is only available to developer sessions
  // The app must run again in this session after this call. This is why the state of the other sessions is not cleared:
  // their app does not run again, so their page would show values that the server does not have anymore.
  static void developerReset(final @Nonnull String sessionId) {
    CACHE.clear();
    final InternalSessionState session = SESSIONS.get(sessionId);
    if (session != null) {
      session.clearStates();
    }
  }

  static @Nonnull UrlContext getUrlContext() {
    final AppExecution currentExecution = CURRENT_EXECUTION_IN_THREAD.get();
    checkState(currentExecution != null, "No active execution context. Please reach out to support.");
    final InternalSessionState session = SESSIONS.get(currentExecution.sessionId);
    checkState(session != null, "No active session. Please reach out to support.");
    return session.getUrlContext();
  }

  static @Nullable NavigationComponent getNavigationComponent() {
    final AppExecution currentExecution = CURRENT_EXECUTION_IN_THREAD.get();
    return (NavigationComponent) findIn(currentExecution, JtComponent.UNIQUE_NAVIGATION_COMPONENT_KEY);

  }

  static void recordComponentInstantiation(final @Nonnull String componentName) {
    final AppExecution currentExecution = CURRENT_EXECUTION_IN_THREAD.get();
    if (currentExecution != null) {
      currentExecution.unusedComponents.compute(componentName, (k, v) -> v == null ? 1 : v + 1);
    } else {
      // we need to support out-of-execution case for Nb
      // just do nothing, the record thing is a nice to have to tell users in dev mode they are not
      // eventually all methods that depend on CURRENT_EXECUTION_IN_THREAD.get() will be a no op if they do not apply in CURRENT_EXECUTION_IN_THREAD
    }
  }

  // see recordComponentInstantiation
  static void recordComponentUsed(final @Nonnull String componentName) {
    final AppExecution currentExecution = CURRENT_EXECUTION_IN_THREAD.get();
    if (currentExecution != null && currentExecution.unusedComponents.containsKey(componentName)) {
      if (currentExecution.unusedComponents.get(componentName) == 1) {
        currentExecution.unusedComponents.remove(componentName);
      } else {
        currentExecution.unusedComponents.compute(componentName, (k, v) -> v - 1);
      }
    }
  }

  static void registerDeveloperSession(final @Nonnull String sessionId) {
    final InternalSessionState sessionState = SESSIONS.computeIfAbsent(sessionId, k -> new InternalSessionState());
    sessionState.setDeveloper(true);
  }

  static boolean isDeveloperSession(final String sessionId) {
    final InternalSessionState sessionState = SESSIONS.get(sessionId);
    // can be relaxed later - for the moment catching bugs early
    checkState(sessionState != null, "Unknown session %s. Please reach out to support.", sessionId);
    return sessionState.isDeveloper();

  }

  private static @Nullable JtComponent<?> findIn(StateManager.AppExecution execution, String internalKey) {
    return execution.componentsOfWholeApp()
                    .filter(c -> c.containsKey(internalKey))
                    .findFirst()
                    .map(m -> m.get(internalKey))
                    .orElse(null);
  }


  /// CAUTION the return values  of the methods below are exposed in the public api
  static @Nonnull TypedMap publicSessionState() {
    final InternalSessionState session = getCurrentSession();
    return new TypedMap(session.getUserState());
  }

  static @Nonnull TypedMap publicComponentsState() {
    final InternalSessionState session = getCurrentSession();
    // NOTE: best would be to have a deep-copy-on-read map
    // here it's the responsibility of the user to not mutate the values inside this map
    // not using Map.copyOf because it rejects null, and a widget without a value is stored as null
    return new TypedMap(Collections.unmodifiableMap(new HashMap<>(session.getUserVisibleComponentsState())),
                        pagePrefix());
  }


}
