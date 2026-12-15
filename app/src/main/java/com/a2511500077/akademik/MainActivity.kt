package com.a2511500077.akademik

import android.os.Bundle
import android.view.View
import android.widget.Toast
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.lifecycleScope
import androidx.recyclerview.widget.LinearLayoutManager
import com.a2511500077.akademik.adapter.MahasiswaAdapter
import com.a2511500077.akademik.api.ApiConfig
import com.a2511500077.akademik.databinding.ActivityMainBinding
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import retrofit2.HttpException
import java.io.IOException
import java.net.SocketTimeoutException
import android.app.Activity
import android.content.Intent
import androidx.activity.result.contract.ActivityResultContracts
import org.json.JSONObject
import retrofit2.Response

class MainActivity : AppCompatActivity() {

    private lateinit var binding: ActivityMainBinding
    private lateinit var adapter: MahasiswaAdapter

    // Buka form tambah dan refresh jika berhasil
    private val tambahLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            loadData()
        }
    }

    private val editLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            Toast.makeText(this, "Data berhasil diupdate", Toast.LENGTH_SHORT).show()
            loadData()
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        binding = ActivityMainBinding.inflate(layoutInflater)
        setContentView(binding.root)

        setupRecyclerView()
        setupActions()
        loadData()
    }

    // Mengatur RecyclerView
    private fun setupRecyclerView() {

        adapter = MahasiswaAdapter(
            onItemClick = { mahasiswa -> showDetail(mahasiswa.id) },
            onEdit = { mahasiswa -> bukaEdit(mahasiswa) },
            onHapus = { mahasiswa -> konfirmasiHapus(mahasiswa) }
        )

        binding.rvMahasiswa.layoutManager =
            LinearLayoutManager(this)

        binding.rvMahasiswa.adapter = adapter
    }

    // Mengatur tombol
    private fun setupActions() {

        binding.btnTambah.setOnClickListener {
            tambahLauncher.launch(
                Intent(this, TambahMahasiswaActivity::class.java)
            )
        }

        binding.btnCari.setOnClickListener {
            val keyword =
                binding.etSearch.text.toString().trim()

            loadData(keyword.ifEmpty { null })
        }

        binding.btnReset.setOnClickListener {
            binding.etSearch.text?.clear()
            loadData()
        }
    }

    // Mengambil data dari API
    private fun loadData(keyword: String? = null) {

        binding.progressBar.visibility = View.VISIBLE
        binding.tvEmpty.visibility = View.GONE

        lifecycleScope.launch {
            try {

                val response = withContext(Dispatchers.IO) {

                    if (keyword.isNullOrEmpty()) {
                        ApiConfig.getApiService()
                            .getDaftarMahasiswa()
                    } else {
                        ApiConfig.getApiService()
                            .searchMahasiswa(keyword)
                    }
                }

                if (response.isSuccessful) {

                    val list = response.body()?.data.orEmpty()

                    adapter.updateData(list)

                    if (list.isEmpty()) {
                        binding.tvEmpty.visibility = View.VISIBLE

                        binding.tvEmpty.text =
                            if (keyword.isNullOrEmpty())
                                "Belum ada data"
                            else
                                "Tidak ditemukan untuk \"$keyword\""

                    } else {
                        binding.tvEmpty.visibility = View.GONE
                    }

                } else {

                    Toast.makeText(
                        this@MainActivity,
                        "Gagal memuat (HTTP ${response.code()})",
                        Toast.LENGTH_SHORT
                    ).show()

                    binding.tvEmpty.visibility = View.VISIBLE
                    binding.tvEmpty.text =
                        "Gagal memuat (HTTP ${response.code()})"
                }

            } catch (e: SocketTimeoutException) {

                binding.tvEmpty.visibility = View.VISIBLE
                binding.tvEmpty.text =
                    "Timeout — periksa IP & port server."

            } catch (e: IOException) {

                binding.tvEmpty.visibility = View.VISIBLE
                binding.tvEmpty.text =
                    "Gagal terhubung (${e.localizedMessage})"

            } catch (e: HttpException) {

                binding.tvEmpty.visibility = View.VISIBLE
                binding.tvEmpty.text =
                    "Kesalahan HTTP (${e.code()})"

            } catch (e: Exception) {

                binding.tvEmpty.visibility = View.VISIBLE
                binding.tvEmpty.text =
                    "Terjadi kesalahan (${e.localizedMessage})"

            } finally {

                binding.progressBar.visibility = View.GONE
            }
        }
    }

    // Mengambil detail mahasiswa berdasarkan ID
    private fun showDetail(id: String) {

        lifecycleScope.launch {
            try {

                val response = withContext(Dispatchers.IO) {
                    ApiConfig.getApiService()
                        .getDetailMahasiswa(id)
                }

                if (response.isSuccessful) {

                    val m = response.body()?.data

                    if (m != null) {

                        AlertDialog.Builder(this@MainActivity)
                            .setTitle(m.nama)
                            .setMessage(
                                "ID: ${m.id}\n" +
                                        "NIM: ${m.nim}\n" +
                                        "Jurusan: ${m.jurusan}"
                            )
                            .setPositiveButton("Tutup", null)
                            .show()

                    } else {

                        Toast.makeText(
                            this@MainActivity,
                            "Data tidak ditemukan",
                            Toast.LENGTH_SHORT
                        ).show()
                    }

                } else {

                    Toast.makeText(
                        this@MainActivity,
                        "Detail gagal (HTTP ${response.code()})",
                        Toast.LENGTH_SHORT
                    ).show()
                }

            } catch (e: Exception) {

                Toast.makeText(
                    this@MainActivity,
                    "Gagal memuat detail (${e.localizedMessage})",
                    Toast.LENGTH_SHORT
                ).show()
            }
        }
    }

    private fun bukaEdit(m: com.a2511500077.akademik.model.Mahasiswa) {
        val intent = Intent(this, EditMahasiswaActivity::class.java).apply {
            putExtra(EditMahasiswaActivity.EXTRA_ID, m.id)
            putExtra(EditMahasiswaActivity.EXTRA_NAMA, m.nama)
            putExtra(EditMahasiswaActivity.EXTRA_NIM, m.nim)
            putExtra(EditMahasiswaActivity.EXTRA_JURUSAN, m.jurusan)
        }
        editLauncher.launch(intent)
    }

    private fun konfirmasiHapus(m: com.a2511500077.akademik.model.Mahasiswa) {
        AlertDialog.Builder(this)
            .setTitle("Hapus?")
            .setMessage("Yakin hapus ${m.nama} (${m.nim})? Tindakan tidak bisa dibatalkan.")
            .setPositiveButton("Hapus") { _, _ -> hapus(m.id) }
            .setNegativeButton("Batal", null)
            .show()
    }

    private fun hapus(id: String) {
        lifecycleScope.launch {
            try {
                val response = withContext(Dispatchers.IO) {
                    ApiConfig.getApiService().deleteMahasiswa(id)
                }
                if (response.isSuccessful && response.body()?.status == true) {
                    Toast.makeText(this@MainActivity, "Dihapus", Toast.LENGTH_SHORT).show()
                    loadData()
                } else {
                    val code = response.code()
                    val msg = if (response.body() != null) {
                        response.body()?.message ?: response.message()
                    } else {
                        parseErrorMessage(response)
                    }
                    Toast.makeText(
                        this@MainActivity,
                        "Gagal hapus ($code): $msg",
                        Toast.LENGTH_LONG
                    ).show()
                }
            } catch (e: Exception) {
                Toast.makeText(
                    this@MainActivity,
                    "Gagal hapus (${e.localizedMessage})",
                    Toast.LENGTH_LONG
                ).show()
            }
        }
    }

    private fun parseErrorMessage(response: Response<*>): String {
        return try {
            val raw = response.errorBody()?.string()
            if (raw.isNullOrEmpty()) return response.message()
            JSONObject(raw).optString("message", response.message())
        } catch (_: Exception) {
            response.message()
        }
    }
}
