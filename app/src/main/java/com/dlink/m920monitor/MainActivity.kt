package com.dlink.m920monitor

import android.content.res.ColorStateList
import android.graphics.Color
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.widget.*
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import org.json.JSONObject
import java.io.OutputStreamWriter
import java.net.HttpURLConnection
import java.net.URL
import java.util.concurrent.Executors

class MainActivity : AppCompatActivity() {

    private lateinit var etRouterIp: EditText
    private lateinit var tvStatus: TextView
    private lateinit var tvOperator: TextView
    private lateinit var tvPci: TextView
    private lateinit var tvCellId: TextView
    private lateinit var tvTac: TextView
    private lateinit var tvEnbid: TextView
    private lateinit var tvBandBanner: TextView
    private lateinit var tvWanIp: TextView
    private lateinit var tvDnsIp: TextView
    private lateinit var tvDlBw: TextView
    private lateinit var tvUlBw: TextView
    private lateinit var tvEarfcn: TextView

    private lateinit var pbRssi: ProgressBar
    private lateinit var tvRssi: TextView
    private lateinit var tvRssiEval: TextView
    private lateinit var tvRssiPct: TextView

    private lateinit var pbRsrp: ProgressBar
    private lateinit var tvRsrp: TextView
    private lateinit var tvRsrpEval: TextView
    private lateinit var tvRsrpPct: TextView

    private lateinit var pbRsrq: ProgressBar
    private lateinit var tvRsrq: TextView
    private lateinit var tvRsrqEval: TextView
    private lateinit var tvRsrqPct: TextView

    private lateinit var pbSinr: ProgressBar
    private lateinit var tvSinr: TextView
    private lateinit var tvSinrEval: TextView
    private lateinit var tvSinrPct: TextView

    private var sessionCookie: String = ""
    private val executor = Executors.newSingleThreadExecutor()
    private val handler = Handler(Looper.getMainLooper())
    private var isMonitoring = true

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        bindViews()

        findViewById<Button>(R.id.btnLogin).setOnClickListener { showLoginDialog() }
        findViewById<Button>(R.id.btnAuto).setOnClickListener { setNetworkMode("0") }
        findViewById<Button>(R.id.btn4G).setOnClickListener { setNetworkMode("3") }
        findViewById<Button>(R.id.btn3G).setOnClickListener { setNetworkMode("2") }
        findViewById<Button>(R.id.btnBandLock).setOnClickListener { showBandLockDialog() }
        findViewById<Button>(R.id.btnRefresh).setOnClickListener { fetchSignalData() }

        startMonitoringLoop()
    }

    private fun bindViews() {
        etRouterIp = findViewById(R.id.etRouterIp)
        tvStatus = findViewById(R.id.tvStatus)
        tvOperator = findViewById(R.id.tvOperator)
        tvPci = findViewById(R.id.tvPci)
        tvCellId = findViewById(R.id.tvCellId)
        tvTac = findViewById(R.id.tvTac)
        tvEnbid = findViewById(R.id.tvEnbid)
        tvBandBanner = findViewById(R.id.tvBandBanner)
        tvWanIp = findViewById(R.id.tvWanIp)
        tvDnsIp = findViewById(R.id.tvDnsIp)
        tvDlBw = findViewById(R.id.tvDlBw)
        tvUlBw = findViewById(R.id.tvUlBw)
        tvEarfcn = findViewById(R.id.tvEarfcn)

        pbRssi = findViewById(R.id.pbRssi)
        tvRssi = findViewById(R.id.tvRssi)
        tvRssiEval = findViewById(R.id.tvRssiEval)
        tvRssiPct = findViewById(R.id.tvRssiPct)

        pbRsrp = findViewById(R.id.pbRsrp)
        tvRsrp = findViewById(R.id.tvRsrp)
        tvRsrpEval = findViewById(R.id.tvRsrpEval)
        tvRsrpPct = findViewById(R.id.tvRsrpPct)

        pbRsrq = findViewById(R.id.pbRsrq)
        tvRsrq = findViewById(R.id.tvRsrq)
        tvRsrqEval = findViewById(R.id.tvRsrqEval)
        tvRsrqPct = findViewById(R.id.tvRsrqPct)

        pbSinr = findViewById(R.id.pbSinr)
        tvSinr = findViewById(R.id.tvSinr)
        tvSinrEval = findViewById(R.id.tvSinrEval)
        tvSinrPct = findViewById(R.id.tvSinrPct)
    }

    private fun updateSignalMetric(
        value: Int,
        min: Int,
        max: Int,
        unit: String,
        pb: ProgressBar,
        tvVal: TextView,
        tvEval: TextView,
        tvPct: TextView
    ) {
        val pct = (((value - min).toFloat() / (max - min).toFloat()) * 100).toInt().coerceIn(0, 100)
        pb.progress = pct
        tvVal.text = "$value $unit"
        tvPct.text = "$pct%"

        val (evalText, colorHex) = when {
            pct >= 75 -> Pair("V.Good", "#00FF00")
            pct >= 60 -> Pair("Good", "#FFA500")
            pct >= 40 -> Pair("Midlde", "#FFA500")
            else -> Pair("Weak", "#FF3300")
        }
        val color = Color.parseColor(colorHex)
        pb.progressTintList = ColorStateList.valueOf(color)
        tvEval.text = evalText
        tvEval.setTextColor(color)
        tvPct.setTextColor(color)
    }

    private fun showLoginDialog() {
        val input = EditText(this)
        input.hint = "Admin Password (default: admin)"
        AlertDialog.Builder(this)
            .setTitle("D-Link DWR-M920 Login")
            .setView(input)
            .setPositiveButton("Login") { _, _ ->
                loginToRouter("admin", input.text.toString())
            }
            .setNegativeButton("Cancel", null)
            .show()
    }

    private fun showBandLockDialog() {
        val bands = arrayOf("Auto (All Bands)", "Band 1 (2100 MHz)", "Band 3 (1800 MHz)", "Band 8 (900 MHz)", "Band 40 (2300 MHz)")
        val bandValues = arrayOf("0", "1", "4", "128", "549755813888")
        AlertDialog.Builder(this)
            .setTitle("LTE Band Lock")
            .setItems(bands) { _, which ->
                setBandLock(bandValues[which])
            }
            .show()
    }

    private fun loginToRouter(user: String, pass: String) {
        val baseUrl = etRouterIp.text.toString().trimEnd('/')
        executor.execute {
            try {
                val url = URL("$baseUrl/boafrm/formLogin")
                val conn = url.openConnection() as HttpURLConnection
                conn.requestMethod = "POST"
                conn.doOutput = true
                conn.instanceFollowRedirects = false
                OutputStreamWriter(conn.outputStream).use {
                    it.write("username=$user&password=$pass&submit.htm?login.htm=Send")
                }
                val cookies = conn.headerFields["Set-Cookie"]
                if (!cookies.isNullOrEmpty()) {
                    sessionCookie = cookies.joinToString("; ")
                }
                handler.post { Toast.makeText(this, "Logged In", Toast.LENGTH_SHORT).show() }
            } catch (e: Exception) {
                handler.post { Toast.makeText(this, "Login Error: ${e.message}", Toast.LENGTH_SHORT).show() }
            }
        }
    }

    private fun startMonitoringLoop() {
        handler.post(object : Runnable {
            override fun run() {
                if (isMonitoring) fetchSignalData()
                handler.postDelayed(this, 2000)
            }
        })
    }

    private fun fetchSignalData() {
        val baseUrl = etRouterIp.text.toString().trimEnd('/')
        executor.execute {
            try {
                val url = URL("$baseUrl/cgi-bin/get_lte_status.cgi")
                val conn = url.openConnection() as HttpURLConnection
                conn.requestMethod = "GET"
                if (sessionCookie.isNotEmpty()) conn.setRequestProperty("Cookie", sessionCookie)
                conn.connectTimeout = 1500
                conn.readTimeout = 1500

                val json = JSONObject(conn.inputStream.bufferedReader().readText())
                val cellIdLong = json.optLong("cell_id", 0L)
                val enbId = cellIdLong / 256
                val sectorId = cellIdLong % 256

                handler.post {
                    tvStatus.text = "Connected"
                    tvStatus.setBackgroundColor(Color.parseColor("#00FF00"))
                    tvOperator.text = json.optString("operator", "MYTEL")
                    tvPci.text = json.optString("pci", "---")
                    tvCellId.text = if (cellIdLong > 0) cellIdLong.toString() else "---"
                    tvTac.text = json.optString("tac", "---")
                    tvEnbid.text = if (cellIdLong > 0) "$enbId/$sectorId" else "---/--"

                    val band = json.optString("band", "--")
                    val dlEarfcn = json.optString("dl_earfcn", "----")
                    val ulEarfcn = json.optString("ul_earfcn", "----")
                    tvBandBanner.text = "Band: B$band"
                    tvEarfcn.text = "DL:$dlEarfcn  UL:$ulEarfcn"
                    tvDlBw.text = json.optString("dl_bw", "--") + "MHz"
                    tvUlBw.text = json.optString("ul_bw", "--") + "MHz"

                    tvWanIp.text = "WAN IPv4 : " + json.optString("wan_ip", "0.0.0.0")
                    tvDnsIp.text = "DNS IPv4 : " + json.optString("dns1", "8.8.8.8") + "   " + json.optString("dns2", "8.8.4.4")

                    val rssi = json.optInt("rssi", -85)
                    val rsrp = json.optInt("rsrp", -100)
                    val rsrq = json.optInt("rsrq", -10)
                    val sinr = json.optInt("sinr", 10)

                    updateSignalMetric(rssi, -113, -51, "dBm", pbRssi, tvRssi, tvRssiEval, tvRssiPct)
                    updateSignalMetric(rsrp, -140, -44, "dBm", pbRsrp, tvRsrp, tvRsrpEval, tvRsrpPct)
                    updateSignalMetric(rsrq, -20, -3, "dB", pbRsrq, tvRsrq, tvRsrqEval, tvRsrqPct)
                    updateSignalMetric(sinr, -20, 30, "dB", pbSinr, tvSinr, tvSinrEval, tvSinrPct)
                }
            } catch (e: Exception) {
                handler.post {
                    tvStatus.text = "Disconnected"
                    tvStatus.setBackgroundColor(Color.parseColor("#FF0000"))
                }
            }
        }
    }

    private fun setNetworkMode(mode: String) {
        sendPostCommand("/boafrm/formLteSet", "network_mode=$mode")
    }

    private fun setBandLock(bandMask: String) {
        sendPostCommand("/boafrm/formLteBandLock", "lte_band=$bandMask")
    }

    private fun sendPostCommand(endpoint: String, body: String) {
        val baseUrl = etRouterIp.text.toString().trimEnd('/')
        executor.execute {
            try {
                val url = URL("$baseUrl$endpoint")
                val conn = url.openConnection() as HttpURLConnection
                conn.requestMethod = "POST"
                conn.doOutput = true
                if (sessionCookie.isNotEmpty()) conn.setRequestProperty("Cookie", sessionCookie)
                OutputStreamWriter(conn.outputStream).use { it.write(body) }
                conn.responseCode
                handler.post { Toast.makeText(this, "Done", Toast.LENGTH_SHORT).show() }
            } catch (e: Exception) {
                handler.post { Toast.makeText(this, "Error: ${e.message}", Toast.LENGTH_SHORT).show() }
            }
        }
    }

    override fun onDestroy() {
        super.onDestroy()
        isMonitoring = false
        executor.shutdown()
    }
}
