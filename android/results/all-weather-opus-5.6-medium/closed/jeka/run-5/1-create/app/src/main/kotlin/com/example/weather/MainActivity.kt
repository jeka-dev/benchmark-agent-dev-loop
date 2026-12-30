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
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import kotlinx.coroutines.launch

class MainActivity : AppCompatActivity() {

    private val viewModel: CitiesViewModel by viewModels {
        viewModelFactory {
            initializer { CitiesViewModel((application as WeatherApplication).citySource) }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        val adapter = CitiesAdapter()
        val cities = findViewById<RecyclerView>(R.id.cities)
        cities.layoutManager = LinearLayoutManager(this)
        cities.adapter = adapter
        keepOutOfSystemBars(findViewById(R.id.root), cities)

        findViewById<View>(R.id.refresh).setOnClickListener { viewModel.refresh() }

        val noConnection = findViewById<View>(R.id.no_connection)
        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                viewModel.state.collect { state ->
                    adapter.submitList(state.cities)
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
