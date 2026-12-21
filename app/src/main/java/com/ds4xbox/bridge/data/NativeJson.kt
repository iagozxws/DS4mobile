package com.ds4xbox.bridge.data

import com.ds4xbox.bridge.domain.model.EngineState
import com.ds4xbox.bridge.domain.model.NativeStatus
import com.ds4xbox.bridge.domain.model.ProbeDevice
import com.ds4xbox.bridge.domain.model.ProbeResult
import com.ds4xbox.bridge.domain.model.UinputNode
import org.json.JSONException
import org.json.JSONObject

internal object NativeJson {

    fun parseStatus(json: String): NativeStatus? = try {
        val o = JSONObject(json)
        NativeStatus(
            engine = when (o.optInt("state", 0)) {
                1 -> EngineState.WAITING_FOR_DS4
                2 -> EngineState.RUNNING
                3 -> EngineState.ERROR
                else -> EngineState.STOPPED
            },
            ds4Connected = o.optBoolean("ds4Connected", false),
            ds4Name = o.optString("ds4Name", ""),
            ds4Path = o.optString("ds4Path", ""),
            ds4Address = o.optString("ds4Uniq", ""),
            ds4Bus = o.optString("ds4Bus", ""),
            profile = o.optString("profile", ""),
            virtualCreated = o.optBoolean("virtualCreated", false),
            rumbleSupported = o.optBoolean("rumbleSupported", false),
            rumbleActive = o.optBoolean("rumbleActive", false),
            error = o.optString("error", ""),
            latencyLastUs = o.optLong("latencyLastUs", 0L),
            latencyMaxUs = o.optLong("latencyMaxUs", 0L),
            events = o.optLong("events", 0L)
        )
    } catch (_: JSONException) {
        null
    }

    fun parseProbe(json: String): ProbeResult? = try {
        val o = JSONObject(json)
        val nodes = o.optJSONArray("uinput")
        val devs = o.optJSONArray("devices")
        val nodeList = ArrayList<UinputNode>()
        if (nodes != null) {
            for (i in 0 until nodes.length()) {
                val n = nodes.getJSONObject(i)
                nodeList.add(UinputNode(n.optString("path"), n.optBoolean("exists"), n.optBoolean("rw")))
            }
        }
        val deviceList = ArrayList<ProbeDevice>()
        if (devs != null) {
            for (i in 0 until devs.length()) {
                val d = devs.getJSONObject(i)
                deviceList.add(
                    ProbeDevice(
                        path = d.optString("path"),
                        name = d.optString("name"),
                        address = d.optString("uniq"),
                        bus = d.optString("bus"),
                        vendorId = d.optString("vendor"),
                        productId = d.optString("product"),
                        result = d.optString("result"),
                        profile = d.optString("profile"),
                        rumble = d.optBoolean("rumble")
                    )
                )
            }
        }
        ProbeResult(
            uid = o.optInt("uid", -1),
            uinputNodes = nodeList,
            inputDirReadable = o.optBoolean("inputDirReadable", false),
            openDenied = o.optInt("openDenied", 0),
            devices = deviceList
        )
    } catch (_: JSONException) {
        null
    }
}
