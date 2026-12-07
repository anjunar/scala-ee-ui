// The landing page's starter (site/starter) as downloads under `starters/` (UI8, D4).
//
// The page shows these files through LandingSources, which sbt generates from the same directory, so what a reader
// downloads is what the page shows and what the build compiles (project/LandingSourcesGenerator.scala).
// In development Vite's middleware serves them; a client build emits them, so that the prerendered site has them too.

import { readFileSync } from "node:fs"
import { resolve } from "node:path"

import { projectRoot } from "./site-config.mjs"

const starterRoot = resolve(projectRoot, "starter")

/** The download's name and the file it is read from, relative to site/starter. */
export const starterFiles = {
  "build.sbt": "build.sbt",
  "plugins.sbt": "project/plugins.sbt",
  "build.properties": "project/build.properties",
  "Counter.scala": "src/main/scala/example/Counter.scala",
  "Main.scala": "src/main/scala/example/Main.scala",
  "index.html": "index.html"
}

const read = (name) => readFileSync(resolve(starterRoot, starterFiles[name]), "utf8").replace(/\r\n/g, "\n")

/** A Vite plug-in that serves the starter under `${base}starters/` and emits it with the client build. */
export function starterDownloads() {
  let base = "/"
  let ssr = false
  return {
    name: "scala-ee-ui-starter-downloads",
    configResolved(config) {
      base = config.base
      ssr = Boolean(config.build.ssr)
    },
    configureServer(server) {
      server.middlewares.use((req, res, next) => {
        const path = (req.url ?? "").split("?")[0]
        const prefix = `${base}starters/`
        const name = path.startsWith(prefix) ? decodeURIComponent(path.slice(prefix.length)) : null
        if (name === null || !Object.hasOwn(starterFiles, name)) return next()
        res.setHeader("content-type", "text/plain; charset=utf-8")
        res.setHeader("content-disposition", `attachment; filename="${name}"`)
        res.end(read(name))
      })
    },
    generateBundle() {
      if (ssr) return
      for (const name of Object.keys(starterFiles)) {
        this.emitFile({ type: "asset", fileName: `starters/${name}`, source: read(name) })
      }
    }
  }
}
