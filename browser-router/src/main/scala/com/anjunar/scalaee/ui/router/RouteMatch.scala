package com.anjunar.scalaee.ui.router

final case class RouteMatch(
    route: Route,
    fullPath: String,
    params: Map[String, String]
)
