package com.simpsonsstore

import com.simpsonsstore.config.AppProperties
import org.springframework.boot.autoconfigure.SpringBootApplication
import org.springframework.boot.context.properties.EnableConfigurationProperties
import org.springframework.boot.runApplication

@SpringBootApplication
@EnableConfigurationProperties(AppProperties::class)
class SimpsonsStoreApplication

fun main(args: Array<String>) {
    runApplication<SimpsonsStoreApplication>(*args)
}
