package gg.top.minecraft.api.models.config

class PluginConfig {
    var api: ApiConfig = ApiConfig()
    var http: HttpConfig = HttpConfig()
    var reporting: ReportingConfig = ReportingConfig()

    class ApiConfig {
        var apiToken: String = ""
        var baseUrl: String = "https://top.gg/api"
    }

    class HttpConfig {
        var enabled: Boolean = true
        var port: Int = 8080
    }

    class ReportingConfig {
        var intervalTicks: Long = 1200
    }
}
