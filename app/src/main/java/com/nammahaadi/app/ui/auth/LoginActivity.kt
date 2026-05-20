package com.nammahaadi.app.ui.auth

import android.content.Intent
import android.os.Bundle
import android.view.View
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import com.google.firebase.auth.FirebaseAuth
import com.nammahaadi.app.databinding.ActivityLoginBinding
import com.nammahaadi.app.ui.MainActivity

class LoginActivity : AppCompatActivity() {

    private lateinit var binding: ActivityLoginBinding
    private val auth = FirebaseAuth.getInstance()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityLoginBinding.inflate(layoutInflater)
        setContentView(binding.root)

        // Already signed in → go to main
        if (auth.currentUser != null) {
            goToMain()
            return
        }

        setupUI()
    }

    private fun setupUI() {
        var isLoginMode = true

        fun updateMode() {
            binding.tvTitle.text = if (isLoginMode) "Welcome Back!\nNamma-Haadi" else "Join\nNamma-Haadi"
            binding.btnSubmit.text = if (isLoginMode) "Login" else "Sign Up"
            binding.tvToggle.text = if (isLoginMode) "New user? Sign Up" else "Already a member? Login"
            binding.tilName.visibility = if (isLoginMode) View.GONE else View.VISIBLE
        }

        updateMode()

        binding.tvToggle.setOnClickListener {
            isLoginMode = !isLoginMode
            updateMode()
        }

        binding.btnSubmit.setOnClickListener {
            val email = binding.etEmail.text.toString().trim()
            val password = binding.etPassword.text.toString()
            val name = binding.etName.text.toString().trim()

            if (email.isEmpty() || password.isEmpty()) {
                Toast.makeText(this, "Please fill all fields", Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }
            if (!isLoginMode && name.isEmpty()) {
                Toast.makeText(this, "Please enter your name", Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }

            binding.progressBar.visibility = View.VISIBLE
            binding.btnSubmit.isEnabled = false

            // BYPASS FOR TESTING: Directly go to main because Firebase is not configured (API key missing)
            // This prevents the "Internal Error" from blocking your testing.
            goToMain()
        }

        binding.btnGuestMode.setOnClickListener {
            // BYPASS FOR TESTING: Directly go to main for guest mode
            goToMain()
        }
    }

    private fun showError(msg: String?) {
        binding.progressBar.visibility = View.GONE
        binding.btnSubmit.isEnabled = true
        Toast.makeText(this, msg ?: "Authentication failed", Toast.LENGTH_LONG).show()
    }

    private fun goToMain() {
        startActivity(Intent(this, MainActivity::class.java))
        finish()
    }
}
