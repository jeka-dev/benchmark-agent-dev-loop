package com.example.weather

import android.os.Bundle
import android.view.View
import androidx.activity.ComponentActivity
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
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

class MainActivity : ComponentActivity() {

    private val viewModel: WeatherViewModel by viewModels {
        viewModelFactory {
            initializer {
                val app = application as WeatherApp
                WeatherViewModel(app.citySource, app.cityStore, app.maxCities)
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContentView(R.layout.activity_main)
        keepClearOfSystemBars(findViewById(R.id.root))

        val cityAdapter = CityAdapter()
        val getPaidVersionAdapter = GetPaidVersionAdapter()
        findViewById<RecyclerView>(R.id.cities).let {
            it.layoutManager = LinearLayoutManager(this)
            it.adapter = ConcatAdapter(cityAdapter, getPaidVersionAdapter)
        }
        findViewById<View>(R.id.refresh).setOnClickListener { viewModel.refresh() }

        val noConnection = findViewById<View>(R.id.no_connection)
        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                viewModel.state.collect {
                    cityAdapter.show(it.cities)
                    getPaidVersionAdapter.show(it.moreCities)
                    noConnection.isVisible = it.noConnection
                }
            }
        }
    }

    private fun keepClearOfSystemBars(root: View) {
        ViewCompat.setOnApplyWindowInsetsListener(root) { view, insets ->
            val bars = insets.getInsets(
                WindowInsetsCompat.Type.systemBars() or WindowInsetsCompat.Type.displayCutout()
            )
            view.updatePadding(bars.left, bars.top, bars.right, bars.bottom)
            WindowInsetsCompat.CONSUMED
        }
    }
}
