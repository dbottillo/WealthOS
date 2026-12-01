package com.wealthos.server

import io.ktor.serialization.kotlinx.json.*
import io.ktor.server.application.*
import io.ktor.server.engine.*
import io.ktor.server.netty.*
import io.ktor.server.plugins.contentnegotiation.*
import io.ktor.server.plugins.cors.routing.*
import io.ktor.server.request.*
import io.ktor.server.response.*
import io.ktor.server.routing.*
import kotlinx.serialization.json.Json
import com.wealthos.common.toDto

fun main() {
    println("Starting server on http://localhost:8080...")
    embeddedServer(Netty, port = 8080, host = "0.0.0.0") {
        module(SpendingPeriodRepository())
    }.start(wait = true)
}

fun Application.module(repository: SpendingPeriodRepository) {
    install(CORS) {
        val allowedHost = System.getenv("ALLOWED_HOST") ?: "localhost:8081"
        println("Configuring CORS with ALLOWED_HOST: $allowedHost")
        
        if (allowedHost == "*" || allowedHost.isEmpty()) {
            println("CORS: Allowing any host")
            anyHost()
        } else {
            // Remove protocol and trailing slash if present
            val hostOnly = allowedHost
                .removePrefix("http://")
                .removePrefix("https://")
                .split("/")[0]
            
            println("CORS: Allowing specific host: $hostOnly")
            allowHost(hostOnly, schemes = listOf("http", "https"))
        }
        allowMethod(io.ktor.http.HttpMethod.Get)
        allowMethod(io.ktor.http.HttpMethod.Post)
        allowMethod(io.ktor.http.HttpMethod.Put)
        allowMethod(io.ktor.http.HttpMethod.Delete)
        allowMethod(io.ktor.http.HttpMethod.Options)
        allowHeader(io.ktor.http.HttpHeaders.ContentType)
        allowHeader(io.ktor.http.HttpHeaders.Authorization)
        allowNonSimpleContentTypes = true
    }

    // Database initialization
    try {
        DatabaseFactory.connectAndMigrate()
    } catch (e: Exception) {
        log.error("Failed to connect to database: ${e.message}")
        println("ERROR: Failed to connect to database: ${e.message}")
    }

    install(ContentNegotiation) {
        json(Json {
            ignoreUnknownKeys = true
            prettyPrint = true
            isLenient = true
        })
    }

    routing {
        get("/health") {
            call.respond(mapOf("status" to "UP"))
        }

        apiRoutes(repository)

        post("/api/migrate") {
            val apiKey = System.getenv("NOTION_API_KEY") ?: ""
            val databaseId = System.getenv("NOTION_DATABASE_ID") ?: "9a1f95e6fdeb42db9cf4690bc97aab8d"
            
            println("Migration triggered. API Key present: ${apiKey.isNotEmpty()}, Database ID: $databaseId")
            
            if (apiKey.isEmpty()) {
                println("ERROR: Notion API key is missing")
                call.respond(io.ktor.http.HttpStatusCode.InternalServerError, "Notion API key not set")
                return@post
            }
            try {
                val summary = NotionMigrationService(apiKey, databaseId, repository).migrate()
                println("Migration successful: $summary")
                call.respond(io.ktor.http.HttpStatusCode.OK, summary)
            } catch (e: Exception) {
                println("ERROR: Migration failed: ${e.message}")
                e.printStackTrace()
                call.respond(io.ktor.http.HttpStatusCode.InternalServerError, "Migration failed: ${e.message}")
            }
        }
    }
}

fun Route.apiRoutes(repository: SpendingPeriodRepository) {
    route("/api/periods") {
        get {
            val periods = repository.findAll()
            println("GET /api/periods: Found ${periods.size} periods")
            call.respond(periods.map { it.toDto() })
        }
        get("/{id}") {
            val id = call.parameters["id"]?.toIntOrNull()
            if (id == null) {
                call.respond(io.ktor.http.HttpStatusCode.BadRequest)
                return@get
            }
            val period = repository.findById(id)
            if (period == null) {
                call.respond(io.ktor.http.HttpStatusCode.NotFound)
            } else {
                call.respond(period.toDto())
            }
        }
        post {
            val period = call.receive<com.wealthos.common.SpendingPeriod>()
            val id = repository.add(period)
            call.respond(io.ktor.http.HttpStatusCode.Created, mapOf("id" to id))
        }
        put("/{id}") {
            val id = call.parameters["id"]?.toIntOrNull()
            if (id == null) {
                call.respond(io.ktor.http.HttpStatusCode.BadRequest)
                return@put
            }
            val period = call.receive<com.wealthos.common.SpendingPeriod>()
            if (repository.update(id, period)) {
                call.respond(io.ktor.http.HttpStatusCode.OK)
            } else {
                call.respond(io.ktor.http.HttpStatusCode.NotFound)
            }
        }
        delete("/{id}") {
            val id = call.parameters["id"]?.toIntOrNull()
            if (id == null) {
                call.respond(io.ktor.http.HttpStatusCode.BadRequest)
                return@delete
            }
            if (repository.delete(id)) {
                call.respond(io.ktor.http.HttpStatusCode.OK)
            } else {
                call.respond(io.ktor.http.HttpStatusCode.NotFound)
            }
        }
    }

    route("/api/categories") {
        get {
            call.respond(repository.getAllCategories())
        }
        put("/{id}/bucket") {
            val id = call.parameters["id"]?.toIntOrNull()
            val bucket = call.receive<Map<String, String>>()["bucket"]
            if (id == null || bucket == null) {
                call.respond(io.ktor.http.HttpStatusCode.BadRequest)
                return@put
            }
            if (repository.updateCategoryBucket(id, bucket)) {
                call.respond(io.ktor.http.HttpStatusCode.OK)
            } else {
                call.respond(io.ktor.http.HttpStatusCode.NotFound)
            }
        }
    }
}
