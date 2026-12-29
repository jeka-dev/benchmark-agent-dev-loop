package com.example.weather

import android.os.Bundle
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.isVisible
import androidx.core.view.updatePadding
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.recyclerview.widget.ConcatAdapter
import androidx.recyclerview.widget.LinearLayoutManager
import com.example.weather.databinding.ActivityMainBinding
import java.io.File
import kotlinx.coroutines.launch
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.OkHttpClient

/** From an Android emulator, 10.0.2.2 is the machine that runs it. */
private const val CITIES_URL = "http://10.0.2.2:8099/cities"

class MainActivity : AppCompatActivity() {

    private val viewModel: WeatherViewModel by viewModels {
        viewModelFactory {
            initializer {
                WeatherViewModel(
                    source = HttpCitySource(OkHttpClient(), CITIES_URL.toHttpUrl()),
                    store = FileCityStore(File(filesDir, "cities.json")),
                    cityLimit = CITY_LIMIT,
                )
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val binding = ActivityMainBinding.inflate(layoutInflater)
        setContentView(binding.root)
        ViewCompat.setOnApplyWindowInsetsListener(binding.root) { view, insets ->
            val bars = insets.getInsets(
                WindowInsetsCompat.Type.systemBars() or WindowInsetsCompat.Type.displayCutout()
            )
            view.updatePadding(bars.left, bars.top, bars.right, bars.bottom)
            insets
        }

        val cities = CityAdapter()
        val paidVersion = PaidVersionAdapter()
        binding.cities.adapter = ConcatAdapter(cities, paidVersion)
        binding.cities.layoutManager = LinearLayoutManager(this)
        binding.refresh.setOnClickListener { viewModel.refresh() }

        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                viewModel.state.collect { state ->
                    // The list changes asynchronously: the text that follows it waits for that.
                    cities.submitList(state.cities) { paidVersion.visible = state.hasMoreCities }
                    binding.noConnection.isVisible = state.noConnection
                }
            }
        }
    }
}
