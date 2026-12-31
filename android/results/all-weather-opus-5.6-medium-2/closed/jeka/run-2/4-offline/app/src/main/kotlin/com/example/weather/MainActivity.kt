package com.example.weather

import android.os.Bundle
import android.view.View
import android.widget.Button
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
                val app = application as WeatherApplication
                WeatherViewModel(app.weatherSource, app.cityStore, BuildConfig.MAX_CITIES)
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)
        keepClearOfSystemBars(findViewById(R.id.root))

        val cityAdapter = CityAdapter()
        val paidVersionAdapter = PaidVersionAdapter()
        findViewById<RecyclerView>(R.id.cities).let {
            it.layoutManager = LinearLayoutManager(this)
            it.adapter = ConcatAdapter(cityAdapter, paidVersionAdapter)
        }
        findViewById<Button>(R.id.refresh).setOnClickListener { viewModel.refresh() }

        val noConnection = findViewById<View>(R.id.no_connection)
        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                viewModel.state.collect { state ->
                    cityAdapter.submitList(state.cities)
                    paidVersionAdapter.isShown = state.moreInPaidVersion
                    noConnection.isVisible = state.noConnection
                }
            }
        }
    }

    /** From Android 15, an app is drawn behind the system bars. */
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
