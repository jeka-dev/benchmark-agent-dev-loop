package com.example.weather

import android.os.Bundle
import android.view.View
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
import androidx.recyclerview.widget.RecyclerView
import kotlinx.coroutines.launch

class MainActivity : AppCompatActivity() {

    private val viewModel: CitiesViewModel by viewModels {
        viewModelFactory {
            initializer {
                val app = application as WeatherApplication
                CitiesViewModel(app.citySource, app.cityStore, BuildConfig.MAX_CITIES)
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        val citiesAdapter = CitiesAdapter()
        val paidVersionAdapter = PaidVersionAdapter()
        val cities = findViewById<RecyclerView>(R.id.cities)
        cities.layoutManager = LinearLayoutManager(this)
        cities.adapter = ConcatAdapter(citiesAdapter, paidVersionAdapter)
        keepOutOfSystemBars(findViewById(R.id.root), cities)

        findViewById<View>(R.id.refresh).setOnClickListener { viewModel.refresh() }

        val noConnection = findViewById<View>(R.id.no_connection)
        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                viewModel.state.collect { state ->
                    // The text comes once the cities are in the list, which stays at its top
                    citiesAdapter.submitList(state.cities) { paidVersionAdapter.isShown = state.hasMoreCities }
                    noConnection.isVisible = state.noConnection
                }
            }
        }
    }

    /** The list scrolls behind the navigation bar, but its last city can be fully shown. */
    private fun keepOutOfSystemBars(root: View, list: View) {
        ViewCompat.setOnApplyWindowInsetsListener(root) { _, insets ->
            val bars = insets.getInsets(
                WindowInsetsCompat.Type.systemBars() or WindowInsetsCompat.Type.displayCutout()
            )
            root.updatePadding(left = bars.left, top = bars.top, right = bars.right)
            list.updatePadding(bottom = bars.bottom)
            insets
        }
    }
}
