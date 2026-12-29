package com.example.weather

import android.os.Bundle
import android.view.View
import android.widget.Button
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
import androidx.recyclerview.widget.RecyclerView
import java.io.File
import kotlinx.coroutines.launch

class MainActivity : AppCompatActivity() {

    private val viewModel: WeatherViewModel by viewModels {
        val store = FileCityStore(File(filesDir, "cities.json"))
        viewModelFactory { initializer { WeatherViewModel(citySource(), store, Edition.current) } }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)
        keepClearOfSystemBars(findViewById(R.id.root))

        val adapter = CityAdapter()
        findViewById<RecyclerView>(R.id.cities).adapter = adapter
        findViewById<Button>(R.id.refresh).setOnClickListener { viewModel.refresh() }
        val error = findViewById<View>(R.id.error)
        val moreInPaid = findViewById<View>(R.id.more_in_paid)

        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                viewModel.state.collect { state ->
                    adapter.submitList(state.cities)
                    error.isVisible = state.noConnection
                    moreInPaid.isVisible = state.moreInPaid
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

    companion object {
        /** Replaced by the tests of the screen. */
        var citySource: () -> CitySource = { WeatherClient() }
    }
}
