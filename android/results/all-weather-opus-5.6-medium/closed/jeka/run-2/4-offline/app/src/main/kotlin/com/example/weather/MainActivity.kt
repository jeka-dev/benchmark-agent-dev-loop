package com.example.weather

import android.os.Bundle
import android.view.View
import androidx.activity.ComponentActivity
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.isVisible
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.recyclerview.widget.ConcatAdapter
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {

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
        keepOutOfSystemBars(findViewById(R.id.root))

        val cityAdapter = CityAdapter()
        val paidVersionAdapter = PaidVersionAdapter()
        findViewById<RecyclerView>(R.id.cities).apply {
            layoutManager = LinearLayoutManager(context)
            adapter = ConcatAdapter(cityAdapter, paidVersionAdapter)
        }
        findViewById<View>(R.id.refresh).setOnClickListener { viewModel.refresh() }

        val error = findViewById<View>(R.id.error)
        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                viewModel.state.collect { state ->
                    cityAdapter.submitList(state.cities)
                    paidVersionAdapter.isShown = state.hasMoreCities
                    error.isVisible = state.noConnection
                }
            }
        }
    }

    private fun keepOutOfSystemBars(root: View) {
        ViewCompat.setOnApplyWindowInsetsListener(root) { view, insets ->
            val bars = insets.getInsets(
                WindowInsetsCompat.Type.systemBars() or WindowInsetsCompat.Type.displayCutout()
            )
            view.setPadding(bars.left, bars.top, bars.right, bars.bottom)
            WindowInsetsCompat.CONSUMED
        }
    }
}
