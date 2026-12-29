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
import com.example.weather.databinding.ActivityMainBinding
import kotlinx.coroutines.launch

class MainActivity : AppCompatActivity() {

    private val viewModel: WeatherViewModel by viewModels {
        viewModelFactory {
            initializer {
                val saved = CitiesFile(application.filesDir.resolve("cities.json"))
                WeatherViewModel(CitiesClient(), saved, BuildConfig.EDITION)
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        val binding = ActivityMainBinding.inflate(layoutInflater)
        setContentView(binding.root)
        keepOutOfSystemBars(binding)

        val cities = CitiesAdapter()
        val paidVersion = PaidVersionAdapter()
        binding.cities.adapter = ConcatAdapter(cities, paidVersion)
        binding.refresh.setOnClickListener { viewModel.refresh() }

        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                viewModel.state.collect { state ->
                    // The text comes after the cities, so that the list stays at its top.
                    cities.submitList(state.cities) { paidVersion.isShown = state.hasHiddenCities }
                    binding.noConnection.isVisible = state.noConnection
                }
            }
        }
    }

    private fun keepOutOfSystemBars(binding: ActivityMainBinding) {
        ViewCompat.setOnApplyWindowInsetsListener(binding.root) { view, insets ->
            val bars = insets.getInsets(
                WindowInsetsCompat.Type.systemBars() or WindowInsetsCompat.Type.displayCutout(),
            )
            view.updatePadding(bars.left, bars.top, bars.right, bars.bottom)
            WindowInsetsCompat.CONSUMED
        }
    }
}
