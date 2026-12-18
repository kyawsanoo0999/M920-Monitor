package com.dlink.m920monitor

import android.content.res.ColorStateList
import android.graphics.Color
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.text.InputType
import android.widget.*
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import java.io.OutputStreamWriter
import java.net.HttpURLConnection
import java.net.URL
import java.util.concurrent.Executors
import java.util.regex.Pattern

class MainActivity : AppCompatActivity() {

    private lateinit var etRouterIp: EditText
    private lateinit var tvStatus: TextView
    private lateinit var tvModel: TextView
    private lateinit var tvOperator: TextView
    private lateinit var tvPci: TextView
    private lateinit var tvCellId: TextView
    private lateinit var tvTac: TextView
    private lateinit var tvEnbid: TextView
    private lateinit var tvPlmn: TextView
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
    private var savedUser: String = "admin"
    private var savedPass: String = ""
    private val executor = Executors.newSingleThreadExecutor()
    private val handler = Handler(Looper.getMainLooper())
    private var isMonitoring = true

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        bindViews()
        resetAllToDisconnected()

        findViewById<Button>(R.id.btnLogin).setOnClickListener { showLoginDialog() }
        findViewById<Button>(R.id.btnAuto).setOnClickListener { setNetworkMode("0") }
        findViewById<Button>(R.id.btn4G).setOnClickListener { setNetworkMode("3") }
        findViewById<Button>(R.id.btn3G).setOnClickListener { setNetworkMode("2") }
        findViewById<Button>(R.id.btnBandLock).setOnClickListener { showBandLockDialog() }
        findViewById<Button>(R.id.btnRefresh).setOnClickListener { fetchRouterRealData() }

        startMonitoringLoop()
    }

    private fun bindViews() {
        etRouterIp = findViewById(R.id.etRouterIp)
        tvStatus = findViewById(R.id.tvStatus)
        tvModel = findViewById(R.id.tvModel)
        tvOperator = findViewById(R.id.tvOperator)
        tvPci = findViewById(R.id.tvPci)
        tvCellId = findViewById(R.id.tvCellId)
        tvTac = findViewById(R.id.tvTac)
        tvEnbid = findViewById(R.id.tvEnbid)
        tvPlmn = findViewById(R.id.tvPlmn)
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

    private fun resetAllToDisconnected() {
        tvStatus.text = "Disconnected"
        tvStatus.setBackgroundColor(Color.parseColor("#FF0000"))
        tvStatus.setTextColor(Color.WHITE)

        tvModel.text = "---"
        tvModel.setBackgroundColor(Color.parseColor("#333333"))
        tvOperator.text = "---"
        tvOperator.setBackgroundColor(Color.parseColor("#333333"))
        tvOperator.setTextColor(Color.WHITE)

        tvPci.text = "---"
        tvCellId.text = "---"
        tvTac.text = "---"
        tvEnbid.text = "---/--"

        tvPlmn.text = "---"
        tvPlmn.setBackgroundColor(Color.parseColor("#222222"))
        tvPlmn.setTextColor(Color.parseColor("#888888"))

        tvBandBanner.text = "Band: --"
        tvBandBanner.setBackgroundColor(Color.parseColor("#333333"))
        tvBandBanner.setTextColor(Color.parseColor("#888888"))

        tvWanIp.text = "WAN IPv4 : 0.0.0.0"
        tvDnsIp.text = "DNS IPv4 : 0.0.0.0   0.0.0.0"
        tvDlBw.text = "-- MHz"
        tvDlBw.setBackgroundColor(Color.parseColor("#333333"))
        tvUlBw.text = "-- MHz"
        tvUlBw.setBackgroundColor(Color.parseColor("#333333"))
        tvEarfcn.text = "DL: ----  UL: ----"
        tvEarfcn.setBackgroundColor(Color.parseColor("#333333"))

        resetMetric(pbRssi, tvRssi, tvRssiEval, tvRssiPct, "dBm")
        resetMetric(pbRsrp, tvRsrp, tvRsrpEval, tvRsrpPct, "dBm")
        resetMetric(pbRsrq, tvRsrq, tvRsrqEval, tvRsrqPct, "dB")
        resetMetric(pbSinr, tvSinr, tvSinrEval, tvSinrPct, "dB")
    }

    private fun resetMetric(pb: ProgressBar, tvVal: TextView, tvEval: TextView, tvPct: TextView, unit: String) {
        pb.progress = 0
        pb.progressTintList = ColorStateList.valueOf(Color.parseColor("#555555"))
        tvVal.text = "-- $unit"
        tvEval.text = "---"
        tvEval.setTextColor(Color.parseColor("#888888"))
        tvPct.text = "0%"
        tvPct.setTextColor(Color.parseColor("#888888"))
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

    // Username တစ်ကွက် + Password တစ်ကွက် Login Dialog
    private fun showLoginDialog() {
        val layout = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(48, 24, 48, 12)
        }

        val etUser = EditText(this).apply {
            hint = "Username (e.g. admin)"
            setText(savedUser)
            isSingleLine = true
        }

        val etPass = EditText(this).apply {
            hint = "Password"
            setText(savedPass)
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PASSWORD
            isSingleLine = true
        }

        layout.addView(etUser)
        layout.addView(etPass)

        AlertDialog.Builder(this)
            .setTitle("Router Login (DWR-M920)")
            .setView(layout)
            .setPositiveButton("Login") { _, _ ->
                savedUser = etUser.text.toString().trim()
                savedPass = etPass.text.toString()
                loginToRouter(savedUser, savedPass)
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
                sendPostCommand("/boafrm/formLteBandLock", "lte_band=${bandValues[which]}")
            }
            .show()
    }

    private fun loginToRouter(user: String, pass: String) {
        val baseUrl = etRouterIp.text.toString().trimEnd('/')
        executor.execute {
            try {
                // D-Link BOA Login Endpoint
                val url = URL("$baseUrl/boafrm/formLogin")
                val conn = url.openConnection() as HttpURLConnection
                conn.requestMethod = "POST"
                conn.doOutput = true
                conn.instanceFollowRedirects = false
                conn.connectTimeout = 3000
                conn.readTimeout = 3000

                val body = "username=$user&password=$pass&submit.htm?login.htm=Send"
                OutputStreamWriter(conn.outputStream).use { it.write(body) }

                val cookies = conn.headerFields["Set-Cookie"]
                if (!cookies.isNullOrEmpty()) {
                    sessionCookie = cookies.joinToString("; ")
                }
                val code = conn.responseCode

                handler.post {
                    if (code in 200..302) {
                        Toast.makeText(this, "Login Request Sent ($code)", Toast.LENGTH_SHORT).show()
                        fetchRouterRealData()
                    } else {
                        Toast.makeText(this, "Login Failed: HTTP $code", Toast.LENGTH_SHORT).show()
                    }
                }
            } catch (e: Exception) {
                handler.post {
                    resetAllToDisconnected()
                    Toast.makeText(this, "Connection Error: ${e.message}", Toast.LENGTH_SHORT).show()
                }
            }
        }
    }

    private fun startMonitoringLoop() {
        handler.post(object : Runnable {
            override fun run() {
                if (isMonitoring) fetchRouterRealData()
                handler.postDelayed(this, 3000)
            }
        })
    }

    private fun fetchRouterRealData() {
        val baseUrl = etRouterIp.text.toString().trimEnd('/')
        executor.execute {
            try {
                // D-Link DWR-M920 Status Pages (Tries standard Realtek/D-Link endpoints)
                val endpoints = listOf(
                    "/status_lte.asp",
                    "/lte_status.asp",
                    "/status.asp",
                    "/home.asp",
                    "/cgi-bin/get_lte_status.cgi"
                )

                var validHtml = ""
                for (ep in endpoints) {
                    try {
                        val url = URL("$baseUrl$ep")
                        val conn = url.openConnection() as HttpURLConnection
                        conn.requestMethod = "GET"
                        if (sessionCookie.isNotEmpty()) conn.setRequestProperty("Cookie", sessionCookie)
                        conn.connectTimeout = 1500
                        conn.readTimeout = 1500

                        if (conn.responseCode == 200) {
                            val text = conn.inputStream.bufferedReader().readText()
                            if (text.contains("rsrp", true) || text.contains("sinr", true) || text.contains("DWR", true) || text.contains("wan", true)) {
                                validHtml = text
                                break
                            }
                        }
                    } catch (_: Exception) { }
                }

                if (validHtml.isEmpty()) {
                    throw Exception("No valid status data from router")
                }

                // Extract real values using Regex from HTML / JS variables / JSON
                val model = extractValue(validHtml, "(?:model|device_name|Product)[\"'\\s:=]+([A-Za-z0-9-]+)") ?: "DWR-M920"
                val operator = extractValue(validHtml, "(?:operator|spn|network_name|ISP)[\"'\\s:=]+([A-Za-z0-9\\s]+)") ?: "---"
                val band = extractValue(validHtml, "(?:band|lte_band|cur_band)[\"'\\s:=]+([B0-9]+)") ?: "--"
                val pci = extractValue(validHtml, "(?:pci|phy_cell_id)[\"'\\s:=]+([0-9]+)") ?: "---"
                val cellIdStr = extractValue(validHtml, "(?:cell_id|cellid|global_cell_id)[\"'\\s:=]+([0-9A-Fa-f]+)") ?: ""
                val tac = extractValue(validHtml, "(?:tac|lac)[\"'\\s:=]+([0-9A-Fa-f]+)") ?: "---"
                val plmn = extractValue(validHtml, "(?:plmn|mcc_mnc)[\"'\\s:=]+([0-9]{5,6})") ?: "---"
                val wanIp = extractValue(validHtml, "(?:wan_ip|ip_addr|wanIp)[\"'\\s:=]+([0-9]+\\.[0-9]+\\.[0-9]+\\.[0-9]+)") ?: "0.0.0.0"

                val rssi = extractInt(validHtml, "(?:rssi)[\"'\\s:=]+(-?[0-9]+)")
                val rsrp = extractInt(validHtml, "(?:rsrp)[\"'\\s:=]+(-?[0-9]+)")
                val rsrq = extractInt(validHtml, "(?:rsrq)[\"'\\s:=]+(-?[0-9]+)")
                val sinr = extractInt(validHtml, "(?:sinr|snr)[\"'\\s:=]+(-?[0-9]+)")

                val cellIdLong = cellIdStr.toLongOrNull() ?: 0L
                val enbId = if (cellIdLong > 0) cellIdLong / 256 else 0L
                val sectorId = if (cellIdLong > 0) cellIdLong % 256 else 0L

                handler.post {
                    tvStatus.text = "Connected"
                    tvStatus.setBackgroundColor(Color.parseColor("#00FF00"))
                    tvStatus.setTextColor(Color.BLACK)

                    tvModel.text = model.trim()
                    tvModel.setBackgroundColor(Color.parseColor("#555555"))

                    tvOperator.text = operator.trim()
                    tvOperator.setBackgroundColor(Color.parseColor("#00FF00"))
                    tvOperator.setTextColor(Color.BLACK)

                    tvPci.text = pci
                    tvCellId.text = if (cellIdStr.isNotEmpty()) cellIdStr else "---"
                    tvTac.text = tac
                    tvEnbid.text = if (cellIdLong > 0) "$enbId/$sectorId" else "---/--"

                    tvPlmn.text = if (plmn != "---") "PLMN : $plmn" else "Connected"
                    tvPlmn.setBackgroundColor(Color.parseColor("#156064"))
                    tvPlmn.setTextColor(Color.BLACK)

                    tvBandBanner.text = if (band != "--") "Band: $band" else "Band: --"
                    tvBandBanner.setBackgroundColor(Color.parseColor("#FFA500"))
                    tvBandBanner.setTextColor(Color.BLACK)

                    tvWanIp.text = "WAN IPv4 : $wanIp"
                    tvDlBw.setBackgroundColor(Color.parseColor("#FFA500"))
                    tvUlBw.setBackgroundColor(Color.parseColor("#FFA500"))
                    tvEarfcn.setBackgroundColor(Color.parseColor("#FFA500"))

                    if (rssi != null) updateSignalMetric(rssi, -113, -51, "dBm", pbRssi, tvRssi, tvRssiEval, tvRssiPct)
                    if (rsrp != null) updateSignalMetric(rsrp, -140, -44, "dBm", pbRsrp, tvRsrp, tvRsrpEval, tvRsrpPct)
                    if (rsrq != null) updateSignalMetric(rsrq, -20, -3, "dB", pbRsrq, tvRsrq, tvRsrqEval, tvRsrqPct)
                    if (sinr != null) updateSignalMetric(sinr, -20, 30, "dB", pbSinr, tvSinr, tvSinrEval, tvSinrPct)
                }
            } catch (e: Exception) {
                handler.post {
                    resetAllToDisconnected()
                }
            }
        }
    }

    private fun extractValue(source: String, regex: String): String? {
        val matcher = Pattern.compile(regex, Pattern.CASE_INSENSITIVE).matcher(source)
        return if (matcher.find()) matcher.group(1) else null
    }

    private fun extractInt(source: String, regex: String): Int? {
        val str = extractValue(source, regex) ?: return null
        return str.toIntOrNull()
    }

    private fun setNetworkMode(mode: String) {
        sendPostCommand("/boafrm/formLteSet", "network_mode=$mode")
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
                handler.post { Toast.makeText(this, "Command Sent", Toast.LENGTH_SHORT).show() }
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
