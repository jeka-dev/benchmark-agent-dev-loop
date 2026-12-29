package com.example.weather

import android.app.Activity
import android.os.Bundle
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import okhttp3.Call
import okhttp3.Callback
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import java.io.File
import java.io.IOException

class MainActivity : Activity() {
    private val client = OkHttpClient()
    private val cache by lazy { File(filesDir, "cities.json") }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)
        findViewById<View>(R.id.refresh).setOnClickListener { load() }
        if (cache.exists()) show(parse(cache.readText()))
        load()
    }

    private fun load() {
        val request = Request.Builder().url("http://10.0.2.2:8099/cities").build()
        client.newCall(request).enqueue(object : Callback {
            override fun onFailure(call: Call, e: IOException) = done(null)

            override fun onResponse(call: Call, response: Response) =
                done(response.use { runCatching { it.body.string().also(::parse) }.getOrNull() })
        })
    }

    private fun done(text: String?) = runOnUiThread {
        findViewById<View>(R.id.offline).visibility = if (text == null) View.VISIBLE else View.GONE
        if (text != null) {
            cache.writeText(text)
            show(parse(text))
        }
    }

    private fun show(cities: List<City>) {
        val list = findViewById<ViewGroup>(R.id.cities)
        list.removeAllViews()
        for (city in cities.take(BuildConfig.MAX_CITIES)) {
            val row = layoutInflater.inflate(R.layout.city, list, false)
            row.findViewById<TextView>(R.id.name).text = city.name
            row.findViewById<TextView>(R.id.temperature).text = city.label()
            list.addView(row)
        }
        findViewById<View>(R.id.upgrade).visibility = if (cities.size > BuildConfig.MAX_CITIES) View.VISIBLE else View.GONE
    }
}
