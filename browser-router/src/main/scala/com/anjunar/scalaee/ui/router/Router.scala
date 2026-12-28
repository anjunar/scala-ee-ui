package com.anjunar.scalaee.ui.router

import com.anjunar.scalaee.ui.browser.{AdoptsHydratedContent, Engine, Rendering, UrlScope}
import com.anjunar.scalaee.ui.component.{AbstractComponent, AbstractCustomComponent, Runtime}
import com.anjunar.scalaee.ui.context.Context
import com.anjunar.scalaee.ui.dsl.DslLayer
import com.anjunar.scalaee.property.{Subscription, Property, ReadOnlyProperty}
import com.anjunar.scalaee.ui.statement.dynamic
import com.anjunar.scalaee.ui.i18n.{I18nConfig, I18nLocale, I18nRuntime}
import org.scalajs.dom

import scala.concurrent.ExecutionContext
import scala.collection.mutable.ArrayBuffer
import scala.util.{Failure, Success}
import scala.util.control.NonFatal
import com.anjunar.scalaee.ui.browser.AsyncRenderContext

class Router private[router] (
    routes: Seq[Route],
    initialUrl: String,
    config: RouterConfig,
    chosenHistory: RouterHistory
)(using ec: ExecutionContext)
    extends AbstractCustomComponent {

  def this(
      routes: Seq[Route],
      initialUrl: String,
      config: RouterConfig = RouterConfig()
  )(using ec: ExecutionContext) =
    this(routes, initialUrl, config, RouterHistory.Browser)

  private var renderToken           = 0
  private var routeAbortController  = Option.empty[dom.AbortController]
  private var asyncCursorContext    = Option.empty[AsyncRenderContext]
  private var browserEnabled        = false
  private var isLive                = false // somebody uses the page: in a browser here, or in one that shows it (16.5)
  private var history               = chosenHistory
  private var lasting               = Option.empty[RoutedComponent] // the page shown, if its route keeps it
  private var currentBrowserUrl     = () => initialUrl
  private var initialized           = false
  private var pendingScroll         = Option.empty[(String, Option[String])]
  private var pendingLoads          = 0
  private var preparingHydration    = false
  private val pageLoadListeners     = ArrayBuffer.empty[RouterState => Unit]
  private val pageResolvedListeners = ArrayBuffer.empty[RouterState => Unit]
  private val loadingProperty       = Property(false)

  /** True until the active navigation's loaders and error boundary have settled. */
  def loading: ReadOnlyProperty[Boolean] = loadingProperty

  /** Registers a navigation-start listener, including the initial route. */
  def onPageLoad(listener: RouterState => Unit): Subscription =
    listen(pageLoadListeners, listener)

  /** Runs after the active page (or its error boundary) is rendered, including nested outlets.
    * Superseded navigations do not emit this event.
    */
  def onPageResolved(listener: RouterState => Unit): Subscription =
    listen(pageResolvedListeners, listener)

  private def listen(
      listeners: ArrayBuffer[RouterState => Unit],
      listener: RouterState => Unit
  ): Subscription = {
    listeners += listener
    Subscription.onClose { listeners -= listener }
  }

  private def notifyListeners(
      listeners: ArrayBuffer[RouterState => Unit],
      state: RouterState,
      token: Int
  ): Unit =
    listeners.toVector.foreach { listener =>
      if (token == renderToken && stateProperty.get == state && !isDisposed) {
        try listener(state)
        catch { case NonFatal(error) => ec.reportFailure(error) }
      }
    }

  private def finishPage(token: Int): Unit =
    if (token == renderToken && pendingLoads == 0 && !preparingHydration && loadingProperty.get) {
      val resolved = stateProperty.get
      loadingProperty.set(false)
      if (token == renderToken) {
        schedulePendingScroll()
        notifyListeners(pageResolvedListeners, resolved, token)
      }
    }

  private val stateProperty =
    Property(RouterState("/", "/", Nil, QueryParams.empty, "", "", None))

  def state: ReadOnlyProperty[RouterState] =
    stateProperty

  private val responseStatusProperty =
    Property(200)

  /** HTTP status represented by the currently rendered route boundary. */
  def responseStatus: ReadOnlyProperty[Int] =
    responseStatusProperty

  private val componentProperty =
    Property[AbstractComponent](Router.emptyComponent())

  override def compose(): Unit = {
    Router.RouterContext.provide(this)(using this)

    initializeStateIfNeeded()

    val hydrating = Rendering.isHydrating(using this)
    asyncCursorContext = Rendering.asyncContext(using this)
    browserEnabled = Rendering.isBrowser(using this)
    isLive = Rendering.isLive(using this)
    if (chosenHistory eq RouterHistory.Browser) history = RouterHistory.of(this)
    // A browser scrolls to the fragment of a document that it loads; of a page on a server it knows no element by then.
    if (isLive && !browserEnabled) stateProperty.get.fragment.foreach(id => pendingScroll = Some(stateProperty.get.url -> Some(id)))
    currentBrowserUrl = () => Rendering.browserUrl(using this).getOrElse(initialUrl)

    own(Subscription.onClose {
      renderToken += 1
      routeAbortController.foreach(_.abort())
      pageLoadListeners.clear()
      pageResolvedListeners.clear()
      loadingProperty.set(false)
    })

    if (hydrating) {
      preparingHydration = true
      prepareInitialHydrationRoute()
    }

    DslLayer.render(this) {
      dynamic(componentProperty)
    }
    preparingHydration = false
    finishPage(renderToken)

    if (!hydrating) {
      resolveCurrentRoute()
    }

    installPopStateListener()
  }

  def hrefFor(path: String): String =
    hrefFor(path, None)

  def appPathFor(path: String): String =
    appPathFor(path, None)

  /** The page's address as the browser shows it, with base path and language (see [[RouterConfig]]). */
  def hrefFor(to: PageAddress): String =
    hrefFor(to.url)

  /** `hrefFor` for a link that gives its own tree's runtime, which is the router's own before it is mounted. */
  private[router] def hrefFor(path: String, asking: Option[I18nRuntime]): String = {
    val runtime = i18n(asking)
    RouterUrlResolver.resolve(path, config, runtime, Some(currentLocale(runtime))).url
  }

  private[router] def appPathFor(path: String, asking: Option[I18nRuntime]): String =
    RouterUrlResolver.resolve(path, config, i18n(asking)).path

  /** The i18n runtime of the router's tree (6.6), `None` for a tree without catalogues. A router is made and provided
    * by the component that holds it and mounted later as the outlet, so a link composed before the outlet, a header's,
    * asks it while it is in no tree yet; that link gives its own tree's runtime, the tree the router will be mounted
    * in (UI8). 1.x found none there either, through its lexical lookup, and fell back to the state's locale.
    */
  private def i18n(asking: Option[I18nRuntime]): Option[I18nRuntime] =
    if (isBound) I18nRuntime.current(using this) else asking

  private def prepareInitialHydrationRoute(): Unit = {
    resolveCurrentRoute(hydrating = true)
  }

  def navigate(path: String, replace: Boolean = false): Unit = {
    val nextState = resolve(path, Some(currentLocale))

    if (isLive) {
      pendingScroll = Some(nextState.url -> nextState.fragment)

      // A navigation to the entry already shown replaces it: the active link clicked twice must
      // not stack a duplicate entry for Back to walk through.
      if (replace || nextState == stateProperty.get) history.replaceState(nextState.url)
      else history.pushState(nextState.url)
    }

    applyState(nextState)
    if (!loadingProperty.get) schedulePendingScroll()
  }

  /** Leaves the page shown for the one at `path`, for a form that has been saved: through the browser's history if the
    * page was opened from there, so that the list is as it was left, searched and scrolled, and Back does not lead into
    * the form again. Otherwise, on a bookmark for one, its entry is replaced. A `path` without a query is that page
    * whatever its query was.
    */
  def back(path: String): Unit =
    if (!isLive || !history.back(resolve(path, Some(currentLocale)).url)) navigate(path, replace = true)

  def back(to: PageAddress): Unit = back(to.url)

  /** Goes to a page of the application, see [[PageContract]]. */
  def navigate(to: PageAddress): Unit =
    navigate(to.url)

  def navigate(to: PageAddress, replace: Boolean): Unit =
    navigate(to.url, replace)

  /** Adopts the entry the browser moved to on Back/Forward.
    *
    * The entry is the browser's: its URL is read, never written back, and its scroll position is
    * the browser's to restore. Writing it would drop the fragment the entry was created with and
    * scrolling would override the restored position -- so neither happens here.
    */
  private def restoreHistoryEntry(): Unit = {
    pendingScroll = None
    applyState(resolve(currentBrowserUrl(), Some(currentLocale)))
  }

  private def applyState(nextState: RouterState): Unit = {
    val previous = stateProperty.get
    // A fragment of the page shown is a place on that page, not another page: its component stays, with its state,
    // and the navigation only scrolls (UI8, the landing page's links to its sections).
    val changed = nextState != previous && nextState != previous.copy(hash = nextState.hash)

    stateProperty.set(nextState)
    synchronizeI18n(nextState)
    // Resolve outside Property's notification chain: lifecycle listeners may themselves navigate.
    if (isBound && !isDisposed) {
      if (!changed) lasting.foreach(_.moveTo(nextState))
      else if (lasts(previous, nextState)) stay(nextState)
      else resolveCurrentRoute()
    }
  }

  /** Whether the page shown is that of both states. */
  private def lasts(previous: RouterState, next: RouterState): Boolean =
    lasting.nonEmpty && pendingLoads == 0 && previous.locale == next.locale &&
      previous.matches.length == next.matches.length &&
      previous.matches.lazyZip(next.matches).forall((shown, wanted) => shown.route eq wanted.route) &&
      previous.matches.init.map(_.params) == next.matches.init.map(_.params)

  /** A navigation that the page shown makes itself. */
  private def stay(next: RouterState): Unit = {
    val token = renderToken
    notifyListeners(pageLoadListeners, next, token)
    if (token == renderToken && stateProperty.get == next && !isDisposed) {
      lasting.foreach(_.moveTo(next))
      notifyListeners(pageResolvedListeners, next, token)
    }
  }

  /** The address of `path` in another language. It is the same in every language where the router's addresses name none
    * ([[RouterConfig]]); such an application changes the language of its [[I18nRuntime]] instead.
    */
  def localizedPath(path: String, locale: I18nLocale): String =
    RouterUrlResolver.buildBrowserPath(
      RouterUrlResolver.normalizePath(path),
      Some(locale),
      config
    )

  /** The page's address in another language, with its query and fragment. */
  def localizedPath(to: PageAddress, locale: I18nLocale): String =
    localizedPath(to.path, locale) + to.suffix

  private def initializeStateIfNeeded(): Unit =
    if (!initialized) {
      // An address without a language stands for the default one where addresses name it, and else says nothing of it.
      val initialState =
        resolve(initialUrl, if (config.localeInPath) None else Some(currentLocale))

      stateProperty.set(initialState)
      synchronizeI18n(initialState)
      initialized = true
    }

  private def resolveCurrentRoute(): Unit =
    resolveCurrentRoute(hydrating = false)

  private def resolveCurrentRoute(hydrating: Boolean): Unit = {
    renderToken += 1
    routeAbortController.foreach(_.abort())
    routeAbortController = Option.when(browserEnabled)(new dom.AbortController())

    val token = renderToken
    val state = stateProperty.get
    pendingLoads = 0
    lasting = None
    loadingProperty.set(true)
    notifyListeners(pageLoadListeners, state, token)
    if (token != renderToken || stateProperty.get != state || isDisposed) return

    state.matches.headOption match {
      case Some(_) =>
        // From the route, not a constant: an error page reached directly by its own path answers
        // with its own status. Otherwise `/404` would be a 200 for anything that reads status
        // codes -- and the prerendered 404.html is exactly such a direct render.
        responseStatusProperty.set(state.matches.last.route.status)

        val context =
          RouteRenderContext(this, state, state.matches, index = 0, token = token)

        loadRoute(context, componentProperty, hydrating, asyncCursorContext)

      case None =>
        renderFailure(RouteFailure.NotMatched(state), hydrating)
    }
  }

  private[router] def loadNestedRoute(
      parentContext: RouteRenderContext,
      target: Property[AbstractComponent],
      outlet: AbstractComponent
  ): Unit = {
    val childIndex = parentContext.index + 1

    if (parentContext.token != renderToken) {
      target.set(Router.emptyComponent())
    } else {
      parentContext.matches.lift(childIndex) match {
        case Some(_) =>
          loadRoute(
            parentContext.copy(index = childIndex),
            target,
            hydrating = Rendering.isHydrating(using outlet),
            asyncContext = Rendering.asyncContext(using outlet)
          )

        case None =>
          target.set(Router.emptyComponent())
      }
    }
  }

  private def loadRoute(
      renderContext: RouteRenderContext,
      target: Property[AbstractComponent],
      hydrating: Boolean,
      asyncContext: Option[AsyncRenderContext]
  ): Unit = {
    val context = routeContext(renderContext)
    val route   = context.routeMatch.route
    pendingLoads += 1

    def completed(): Unit =
      if (renderContext.token == renderToken) {
        pendingLoads -= 1
        finishPage(renderContext.token)
      }

    def show(component: AbstractComponent): Unit = {
      val routed = new RoutedComponent(component, renderContext)
      if (renderContext.index == renderContext.matches.length - 1 && renderContext.failure.isEmpty && route.load.isInstanceOf[Route.Lasting])
        lasting = Some(routed)
      target.set(routed)
    }

    // While hydrating, the server's render is the answer to this request. A load that fails only in
    // the browser keeps it: an error page in its place would show a failure the request never had,
    // and a crawler that renders the page would index that error page.
    def failedWhileHydrating(error: Throwable): Unit = {
      target.set(RoutedComponent.adoptingServerRender(renderContext))
      ec.reportFailure(error)
    }

    try {
      val loaded = route.load(context)

      loaded.value match {
        case Some(Success(component)) =>
          if (renderContext.token == renderToken) show(component)
          completed()

        case Some(Failure(error)) =>
          if (renderContext.token == renderToken) {
            if (hydrating) failedWhileHydrating(error)
            else handleRouteFailure(error, context, hydrating)
          }
          completed()

        case None =>
          if (hydrating) {
            // Keep the server-rendered range in place until the asynchronous loader has completed.
            target.set(RoutedComponent.adoptingServerRender(renderContext))
          }
          // Keep the currently mounted page until this loader succeeds. On first mount the
          // outlet is empty; SSR joins the future through AsyncRenderContext below.

          val handled =
            loaded.transform { result =>
              val renderMayContinue =
                asyncContext.forall(_.isActive) || (isLive && !hydrating)

              if (renderContext.token == renderToken && renderMayContinue) {
                result match {
                  case Success(component) =>
                    show(component)

                  // The placeholder set above already holds the server render.
                  case Failure(error) if hydrating =>
                    ec.reportFailure(error)

                  case Failure(error) =>
                    handleRouteFailure(error, context, hydrating)
                }
                completed()
              }

              Success(())
            }(using Engine.continuing(this, ec))

          asyncContext.foreach(_.add(handled))
      }
    } catch {
      case error: Throwable =>
        if (renderContext.token == renderToken) {
          if (hydrating) failedWhileHydrating(error)
          else handleRouteFailure(error, context, hydrating)
          completed()
        }
    }
  }

  private def routeContext(renderContext: RouteRenderContext): RouteContext = {
    val routeMatch = renderContext.matches(renderContext.index)
    val pathParams =
      renderContext.matches
        .take(renderContext.index + 1)
        .foldLeft(Map.empty[String, String])(_ ++ _.params)

    RouteContext(
      path = renderContext.state.path,
      url = renderContext.state.url,
      browserPath = renderContext.state.browserPath,
      fullPath = routeMatch.fullPath,
      pathParams = pathParams,
      queryParams = renderContext.state.queryParams,
      state = renderContext.state,
      routeMatch = routeMatch,
      locale = renderContext.state.locale,
      failure = renderContext.failure,
      signal = routeAbortController.map(_.signal)
    )
  }

  private def handleRouteFailure(
      error: Throwable,
      context: RouteContext,
      hydrating: Boolean
  ): Unit = {
    val renderError =
      isLive || hydrating || config.renderErrorsOnServer

    if (!renderError) {
      throw error
    } else {
      context.failure match {
        case Some(failure) =>
          // The error route itself failed. Forwarding again would resolve to the same route and
          // loop, so this is where it ends.
          renderToken += 1
          pendingLoads = 0
          report(error, context.state)
          fallBack(failure, renderToken)

        case None =>
          renderFailure(RouteFailure.LoadFailed(error, context), hydrating)
      }
    }
  }

  /** Renders the error route configured for `failure`, or the terminal fallback.
    *
    * The result replaces the whole outlet chain rather than the outlet that failed: an error page
    * that appears nested inside the frame of the page it replaces would inherit that page's layout
    * and, through the head, its title and canonical URL.
    *
    * Nothing about the request changes here. `stateProperty` keeps the requested path, history is
    * untouched, and the error route receives the visitor's path in its [[RouteContext]] -- this is
    * a forward, not a navigation.
    */
  private def renderFailure(failure: RouteFailure, hydrating: Boolean): Unit = {
    // Resolved before the token moves: a misconfigured boundary throws, and it has to surface
    // rather than be swallowed by the token guard of the load that is unwinding.
    val target = failureRoute(failure)

    renderToken += 1
    val token = renderToken
    pendingLoads = 0
    lasting = None

    target match {
      case Some(matches) =>
        responseStatusProperty.set(matches.last.route.status)

        loadRoute(
          RouteRenderContext(
            router = this,
            state = failure.state,
            matches = matches,
            index = 0,
            token = token,
            failure = Some(failure)
          ),
          componentProperty,
          hydrating,
          asyncCursorContext
        )

      case None => fallBack(failure, token)
    }
  }

  /** The fallback tells the visitor nothing of why a page failed, so the error goes to the page's error handler. An
    * application that names an error route has the error in its [[RouteContext.failure]].
    */
  private def fallBack(failure: RouteFailure, token: Int): Unit = {
    failure match {
      case RouteFailure.LoadFailed(error, context) => report(error, context.state)
      case _: RouteFailure.NotMatched              => ()
    }
    responseStatusProperty.set(failure.status)
    componentProperty.set(config.fallback(failure))
    finishPage(token)
  }

  private def report(error: Throwable, state: RouterState): Unit =
    environment.errors.handle(error, s"route ${state.path}")

  /** The route chain [[RouterConfig.onFailure]] points at, if it points anywhere.
    *
    * `None` means the application wants no error route for this failure -- the terminal fallback
    * handles it. A path that resolves to nothing, or to a route that answers `200`, is a wiring
    * mistake instead: it would turn every failure into a plausible-looking success, which is the
    * one outcome this mechanism exists to prevent. It is reported rather than absorbed.
    */
  private def failureRoute(failure: RouteFailure): Option[List[RouteMatch]] =
    config.onFailure(failure).map { path =>
      val normalized = RouterUrlResolver.normalizePath(path)

      RouteMatcher.resolve(routes, normalized) match {
        case Nil =>
          throw new IllegalStateException(
            s"RouterConfig.onFailure points at '$normalized' for ${failure.getClass.getSimpleName}, " +
              "but no route matches that path."
          )

        case matches if matches.last.route.status == 200 =>
          throw new IllegalStateException(
            s"The error route '$normalized' declares status 200. Declare it with " +
              s"Route.error(\"$normalized\", status = ${failure.status})."
          )

        case matches =>
          matches
      }
    }

  private def resolve(url: String, preferredLocale: Option[I18nLocale]): RouterState = {
    val resolved =
      RouterUrlResolver.resolve(url, config, I18nRuntime.current(using this), preferredLocale)

    val matches =
      Some(RouteMatcher.resolve(routes, resolved.path))
        .filter(PageContract.areReadable(_, resolved.queryParams))
        .getOrElse(Nil)

    RouterState(
      path = resolved.path,
      browserPath = resolved.browserPath,
      matches = matches,
      queryParams = resolved.queryParams,
      search = resolved.search,
      hash = resolved.hash,
      locale = resolved.locale
    )
  }

  private def synchronizeI18n(state: RouterState): Unit =
    for {
      runtime <- I18nRuntime.current(using this)
      locale  <- state.locale
    } runtime.setLocale(locale)

  private def currentLocale: I18nLocale =
    currentLocale(I18nRuntime.current(using this))

  private def currentLocale(runtime: Option[I18nRuntime]): I18nLocale =
    runtime.map(_.locale.get).getOrElse {
      stateProperty.get.locale.getOrElse(I18nLocale.En)
    }

  private def installPopStateListener(): Unit =
    if (isLive) {
      own(history.onPopState(() => restoreHistoryEntry()))
    }

  private def schedulePendingScroll(): Unit =
    if (isLive && pendingScroll.nonEmpty) {
      history.afterPaint { () =>
        pendingScroll.foreach { case (url, fragment) =>
          if (stateProperty.get.url == url && !loadingProperty.get && history.scrollTo(fragment)) {
            pendingScroll = None
          }
        }
      }
    }

  /** The wrapper around the rendered route.
    *
    * Without a child it is the hydration placeholder: it adopts the server-rendered range without
    * validation instead of rebuilding it. The class name determines the anchor label, so both cases
    * must use the same class -- otherwise the anchor does not match what the server wrote.
    */
  private final class RoutedComponent(
      child: AbstractComponent | Null,
      renderContext: RouteRenderContext
  ) extends AbstractCustomComponent
      with AdoptsHydratedContent {

    private val url = Property(renderContext.state.url)

    /** The address has changed, and the page stays. */
    def moveTo(state: RouterState): Unit = url.set(state.url)

    override private[ui] def adoptsHydratedContent: Boolean = child == null

    override def compose(): Unit = {
      RouteRenderContext.provide(renderContext)(using this)
      // Virtualizing controls need only the current URL and a way to navigate, not the router. The
      // dependency therefore points this way: the router knows UrlScope; scalajs-ui-controls knows
      // no routing.
      val isLasting = lasting.exists(_ eq this)
      UrlScope.provide(new UrlScope {
        def url: String                                        = RoutedComponent.this.url.get
        def navigate(url: String, replace: Boolean): Unit      = renderContext.router.navigate(url, replace)
        override def back(url: String): Unit                   = renderContext.router.back(url)
        override def changes: Option[ReadOnlyProperty[String]] = if (isLasting) Some(RoutedComponent.this.url) else None
      })(using this)
      Option(child).foreach(Runtime.mount(_, this))
    }
  }

  private object RoutedComponent {

    /** Placeholder that adopts and retains the server-rendered tree. */
    def adoptingServerRender(renderContext: RouteRenderContext): RoutedComponent =
      new RoutedComponent(null, renderContext)
  }
}

object Router {

  val RouterContext: Context[Router] =
    Context.create[Router]("Router")

  def router(
      routes: Seq[Route],
      initial: String = null,
      config: RouterConfig = RouterConfig()
  )(using parent: AbstractComponent, ec: ExecutionContext): Router = {
    val startUrl =
      if (initial != null) initial
      else Rendering.browserUrl(using parent).getOrElse("/")

    DslLayer.child(new Router(routes, startUrl, config)) {}
  }

  def current(using component: AbstractComponent): Option[Router] =
    RouterContext.inject

  /** The locale `url` names under `config`'s base path, for the runtime a root starts with (6.6, 12.1): its first
    * segment where `i18n` supports it, else `i18n`'s default. 1.x's `I18nRuntime.managed(config, initialUrl, basePath)`
    * is `I18nRuntime.managed(config, Router.localeOf(initialUrl, routerConfig, config))` given to the environment.
    */
  def localeOf(url: String, config: RouterConfig, i18n: I18nConfig): I18nLocale =
    RouterUrlResolver.localeOf(url, config, i18n.supportedLocales, i18n.defaultLocale)

  def provide(router: Router)(using component: AbstractComponent): Unit =
    RouterContext.provide(router)

  def requireCurrent(using component: AbstractComponent): Router =
    current.getOrElse {
      throw new IllegalStateException("No Router found in the current component tree.")
    }

  def navigate(path: String)(using component: AbstractComponent): Unit =
    requireCurrent.navigate(path)

  def replace(path: String)(using component: AbstractComponent): Unit =
    requireCurrent.navigate(path, replace = true)

  /** Goes to a page of the application, see [[PageContract]]: `Router.navigate(Pages(_.post(slug)))`. */
  def navigate(to: PageAddress)(using component: AbstractComponent): Unit =
    requireCurrent.navigate(to)

  def replace(to: PageAddress)(using component: AbstractComponent): Unit =
    requireCurrent.navigate(to, replace = true)

  /** Leaves the page shown for the one at `path` that it was opened from, see [[Router.back]]. */
  def back(path: String)(using component: AbstractComponent): Unit =
    requireCurrent.back(path)

  def back(to: PageAddress)(using component: AbstractComponent): Unit =
    requireCurrent.back(to)

  /** Renders the next match in a nested route chain.
    *
    * The outlet must be composed by a matched route component. If the current route is the leaf,
    * the outlet renders nothing.
    */
  def routerOutlet()(using parent: AbstractComponent): RouterOutlet =
    DslLayer.child(new RouterOutlet()) {}

  private[router] def emptyComponent(): AbstractComponent =
    new AbstractCustomComponent {}

}
