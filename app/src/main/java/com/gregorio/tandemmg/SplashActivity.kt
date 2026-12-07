package com.gregorio.tandemmg

import android.content.Intent
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import androidx.appcompat.app.AppCompatActivity
import com.gregorio.tandemmg.databinding.ActivitySplashBinding

class SplashActivity : AppCompatActivity() {

    private lateinit var binding: ActivitySplashBinding

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivitySplashBinding.inflate(layoutInflater)
        setContentView(binding.root)

        // Animación de entrada: el logo y la frase aparecen suavemente
        binding.ivLogo.alpha = 0f
        binding.tvSlogan.alpha = 0f
        binding.ivLogo.animate().alpha(1f).setDuration(600).start()
        binding.tvSlogan.animate().alpha(1f).setStartDelay(300).setDuration(600).start()

        // Después de 2 segundos vamos directo al catálogo (el login es después)
        Handler(Looper.getMainLooper()).postDelayed({
            startActivity(Intent(this, MainActivity::class.java))
            finish()
        }, 2000)
    }
}