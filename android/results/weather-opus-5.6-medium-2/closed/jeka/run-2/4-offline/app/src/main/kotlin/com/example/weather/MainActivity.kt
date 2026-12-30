package com.example.weather

import android.os.Bundle
import android.view.View
import android.widget.Button
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.isVisible
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.recyclerview.widget.ConcatAdapter
import androidx.recyclerview.widget.RecyclerView
import kotlinx.coroutines.launch

class MainActivity : AppCompatActivity() {

    private val viewModel: WeatherViewModel by viewModels {
        viewModelFactory {
            initializer {
                val application = application as WeatherApplication
                WeatherViewModel(application.citiesSource, application.citiesStore, BuildConfig.MAX_CITIES)
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        val cities = CitiesAdapter()
        val paidVersion = PaidVersionAdapter()
        findViewById<RecyclerView>(R.id.cities).adapter = ConcatAdapter(cities, paidVersion)
        findViewById<Button>(R.id.refresh).setOnClickListener { viewModel.refresh() }
        val noConnection = findViewById<View>(R.id.no_connection)

        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                viewModel.state.collect { state ->
                    // After the cities, or the list would stay scrolled on this text.
                    cities.submitList(state.cities) { paidVersion.visible = state.moreInPaidVersion }
                    noConnection.isVisible = state.noConnection
                }
            }
        }
    }
}
