package com.anjunar.scalaee.ui.control.data

import com.anjunar.scalaee.property.{ReadOnlyProperty, Subscription}

import scala.concurrent.Future
import scala.scalajs.js

// 1.1.7's remote paging (`ui.core.remote`) without its REST loader: the contract of a sparsely loaded list, its pages,
// its changes and its loader. They are the controls' data model and need no HTTP; a loader that calls a REST resource
// is UI5's (scala-ee-ui-rest), which builds it on the JAX-RS client (UI2, D11).

/** Changes to absolute positions, published after items and paging metadata are consistent. */
sealed trait RemoteListChange[V]

object RemoteListChange {

  /** Materialization/replacement of existing positions; never an insertion of logical rows. */
  final case class RangeLoaded[V](from: Int, untilExclusive: Int) extends RemoteListChange[V]

  /** A local mutation of the remote cache; all indices are absolute, not dense loaded indices. */
  final case class Structural[V](change: ListDataSource.Change[V]) extends RemoteListChange[V]

  /** A replacement result or unknown invalidation. Old positional identities no longer apply. */
  final case class Reset[V]() extends RemoteListChange[V]
}

/** Remote-loading capability for an indexed [[ListDataSource]]. */
trait RemoteListDataSource[V] extends ListDataSource[V] {

  /** True while a coherent indexed update is being assembled. Consumers defer item reads until
    * observeIndexedChanges publishes the completed update; independent loading/error UI may update.
    */
  def isUpdatingItems: Boolean = false

  /** Absolute-position events. Older custom sources conservatively invalidate identities on every
    * change until they implement this contract; dense indices must never be guessed as absolute.
    */
  def observeIndexedChanges(listener: RemoteListChange[V] => Unit): Subscription =
    observeChanges(_ => listener(RemoteListChange.Reset()))

  /** Whether the last replacement of the items has answered another question than the one before it, a new search. A control
    * shows it from its first row on; after a reload of the same, which has the changes of a row, it stays where it is.
    */
  def isOtherQuery: Boolean = false

  /** Number of values that are currently materialized locally. */
  def loadedLength: Int
  def loadedLengthProperty: ReadOnlyProperty[Int]

  def loadingProperty: ReadOnlyProperty[Boolean]
  def errorProperty: ReadOnlyProperty[Option[Throwable]]
  def totalCountProperty: ReadOnlyProperty[Option[Int]]
  def hasMoreProperty: ReadOnlyProperty[Boolean]
  def sortingProperty: ReadOnlyProperty[Vector[RemoteSort]]

  def supportsSorting: Boolean
  def supportsRangeLoading: Boolean
  def canLoadMore: Boolean
  def getSorting: Vector[RemoteSort]

  def isRangeLoaded(fromIndex: Int, toExclusive: Int): Boolean
  def ensureRangeLoaded(fromIndex: Int, toExclusive: Int): Future[?]
  def reload(): Future[?]
  def loadMore(): Future[?]
  def applySorting(sorting: Seq[RemoteSort]): Future[?]
}

final case class RemotePage[V, Query](
    items: Seq[V],
    offset: Option[Int] = None,
    nextQuery: Option[Query] = None,
    totalCount: Option[Int] = None,
    hasMore: Option[Boolean] = None
)

/** Loads a page. The result is a Future, the framework's internal async model; js.Promise appears only at the
  * JavaScript boundary ([[RemoteLoader.fromPromise]]).
  */
trait RemoteLoader[V, Query] {
  def load(query: Query): Future[RemotePage[V, Query]]
}

object RemoteLoader {

  def apply[V, Query](loadFn: Query => Future[RemotePage[V, Query]]): RemoteLoader[V, Query] =
    new RemoteLoader[V, Query] {
      override def load(query: Query): Future[RemotePage[V, Query]] =
        loadFn(query)
    }

  /** JavaScript boundary: adapts a Promise-based loader to the internal Future model. Exactly one conversion at a
    * named location.
    */
  def fromPromise[V, Query](loadFn: Query => js.Promise[RemotePage[V, Query]]): RemoteLoader[V, Query] =
    RemoteLoader(query => loadFn(query).toFuture)
}
