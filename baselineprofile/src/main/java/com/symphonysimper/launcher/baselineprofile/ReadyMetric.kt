package com.symphonysimper.launcher.baselineprofile

import androidx.benchmark.macro.ExperimentalMetricApi
import androidx.benchmark.macro.TraceMetric
import androidx.benchmark.traceprocessor.TraceProcessor

/** Time from the process starting to the end of the last [section]. A load can be cancelled and start over. */
@OptIn(ExperimentalMetricApi::class)
class ReadyMetric(private val section: String, private val label: String) : TraceMetric() {
    override fun getMeasurements(captureInfo: CaptureInfo, traceSession: TraceProcessor.Session): List<Measurement> =
        traceSession.query(
            """
            SELECT (slice.ts + slice.dur - process.start_ts) / 1e6 AS ms
            FROM slice JOIN process_track ON slice.track_id = process_track.id JOIN process USING (upid)
            WHERE slice.name = '$section' AND slice.dur > 0 AND process.name = '${captureInfo.targetPackageName}'
            ORDER BY slice.ts + slice.dur DESC LIMIT 1
            """.trimIndent(),
        ).map { Measurement(label, it.double("ms")) }.toList()
}
