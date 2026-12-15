package com.a2511500077.akademik

import android.os.Bundle
import android.view.View
import android.widget.ArrayAdapter
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.lifecycleScope
import com.a2511500077.akademik.api.ApiConfig
import com.a2511500077.akademik.databinding.ActivityEditMahasiswaBinding
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject
import retrofit2.HttpException
import retrofit2.Response
import java.io.IOException
import java.net.SocketTimeoutException

class EditMahasiswaActivity : AppCompatActivity() {

    companion object {
        const val EXTRA_ID = "EXTRA_ID"
        const val EXTRA_NAMA = "EXTRA_NAMA"
        const val EXTRA_NIM = "EXTRA_NIM"
        const val EXTRA_JURUSAN = "EXTRA_JURUSAN"
    }

    private lateinit var binding: ActivityEditMahasiswaBinding
    private var mahasiswaId: String = ""
    private var pilihanJurusan = 0

    // Nama dan ID sesuai tabel jurusan di database
    private val daftarJurusan = listOf(
        "Teknik Informatika" to 1,
        "Sistem Informatika" to 2,
        "Bisnis Digital" to 3,
        "INFORMATIKA TEKNIK" to 4
    )

    private fun parseErrorMessage(response: Response<*>): String {
        return try {
            val raw = response.errorBody()?.string()
            if (raw.isNullOrEmpty()) return response.message()
            JSONObject(raw).optString("message", response.message())
        } catch (_: Exception) {
            response.message()
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityEditMahasiswaBinding.inflate(layoutInflater)
        setContentView(binding.root)

        supportActionBar?.title = "Edit Mahasiswa"
        supportActionBar?.setDisplayHomeAsUpEnabled(true)

        mahasiswaId = intent.getStringExtra(EXTRA_ID).orEmpty()
        binding.tvIdInfo.text = "ID: $mahasiswaId"
        binding.etNama.setText(intent.getStringExtra(EXTRA_NAMA).orEmpty())
        binding.etNim.setText(intent.getStringExtra(EXTRA_NIM).orEmpty())

        // Pilihan jurusan (dropdown Material)
        binding.spJurusan.setAdapter(
            ArrayAdapter(
                this,
                android.R.layout.simple_list_item_1,
                daftarJurusan.map { it.first }
            )
        )
        val namaAwal = intent.getStringExtra(EXTRA_JURUSAN).orEmpty()
        val posisi = daftarJurusan.indexOfFirst { it.first.equals(namaAwal, ignoreCase = true) }
        val awal = if (posisi >= 0) posisi else 0
        binding.spJurusan.setText(daftarJurusan[awal].first, false)
        pilihanJurusan = awal
        binding.spJurusan.setOnItemClickListener { _, _, position, _ ->
            pilihanJurusan = position
        }

        if (mahasiswaId.isEmpty()) {
            Toast.makeText(this, "ID tidak valid", Toast.LENGTH_SHORT).show()
            finish()
            return
        }

        binding.btnSimpan.setOnClickListener { update() }
    }

    override fun onSupportNavigateUp(): Boolean {
        finish()
        return true
    }

    private fun update() {
        val nama = binding.etNama.text.toString().trim()
        val nim = binding.etNim.text.toString().trim()
        val jurusanId = daftarJurusan[pilihanJurusan].second.toString()

        if (nama.isEmpty() || nim.isEmpty()) {
            Toast.makeText(this, "Lengkapi nama dan NIM", Toast.LENGTH_SHORT).show()
            return
        }
        if (nim.length < 8) {
            binding.etNim.error = "NIM minimal 8 karakter"
            return
        }

        binding.btnSimpan.isEnabled = false
        binding.btnSimpan.text = "Mengupdate..."
        binding.progressBar.visibility = View.VISIBLE

        lifecycleScope.launch {
            try {
                val body = mapOf(
                    "nama" to nama,
                    "nim" to nim,
                    "jurusan_id" to jurusanId
                )
                val response = withContext(Dispatchers.IO) {
                    ApiConfig.getApiService().updateMahasiswa(mahasiswaId, body)
                }
                if (response.isSuccessful && response.body()?.status == true) {
                    Toast.makeText(applicationContext, "Data berhasil diupdate", Toast.LENGTH_LONG).show()
                    setResult(RESULT_OK)
                    finish()
                } else {
                    val code = response.code()
                    val msg = if (response.body() != null) {
                        response.body()?.message ?: response.message()
                    } else {
                        parseErrorMessage(response)
                    }
                    Toast.makeText(
                        this@EditMahasiswaActivity,
                        "Gagal ($code): $msg",
                        Toast.LENGTH_LONG
                    ).show()
                }
            } catch (e: SocketTimeoutException) {
                Toast.makeText(this@EditMahasiswaActivity, "Timeout, periksa IP & port", Toast.LENGTH_LONG).show()
            } catch (e: IOException) {
                Toast.makeText(this@EditMahasiswaActivity, "Gagal terhubung (${e.localizedMessage})", Toast.LENGTH_LONG).show()
            } catch (e: HttpException) {
                Toast.makeText(this@EditMahasiswaActivity, "Kesalahan HTTP (${e.code()})", Toast.LENGTH_LONG).show()
            } catch (e: Exception) {
                Toast.makeText(this@EditMahasiswaActivity, "Terjadi kesalahan (${e.localizedMessage})", Toast.LENGTH_LONG).show()
            } finally {
                binding.btnSimpan.isEnabled = true
                binding.btnSimpan.text = "UPDATE"
                binding.progressBar.visibility = View.GONE
            }
        }
    }
}