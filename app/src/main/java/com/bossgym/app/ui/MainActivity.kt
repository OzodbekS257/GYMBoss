package com.bossgym.app.ui

import android.os.Bundle
import androidx.appcompat.app.AppCompatActivity
import androidx.navigation.fragment.NavHostFragment
import androidx.navigation.ui.setupWithNavController
import com.bossgym.app.databinding.ActivityMainBinding

/**
 * Единственная Activity приложения.
 *
 * Экраны — фрагменты внутри NavHostFragment, переключение отдаёт
 * BottomNavigationView: идентификаторы пунктов меню совпадают с
 * идентификаторами точек назначения в графе навигации.
 */
class MainActivity : AppCompatActivity() {

    private lateinit var binding: ActivityMainBinding

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityMainBinding.inflate(layoutInflater)
        setContentView(binding.root)

        val navHostFragment = supportFragmentManager
            .findFragmentById(binding.navHostFragment.id) as NavHostFragment
        binding.bottomNavigation.setupWithNavController(navHostFragment.navController)
    }
}
