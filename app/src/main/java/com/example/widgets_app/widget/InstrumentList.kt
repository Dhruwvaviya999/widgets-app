package com.example.widgets_app.widget

import android.content.Context
import android.util.JsonReader
import android.util.JsonToken
import java.io.BufferedInputStream
import java.io.File
import java.io.IOException
import java.io.InputStream
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.util.zip.GZIPInputStream

/** A commodity until the end of [lastDay]. */
internal data class FutureContract(val symbol: String, val lastDay: LocalDate, val key: String)

/**
 * Everything that can be chosen: a list from the internet that is kept in a file. It is only needed
 * to search, and to find the next contract of a commodity.
 */
class InstrumentList(private val context: Context) {
    private val folder get() = File(context.noBackupFilesDir, "instruments")
    private val instruments get() = File(folder, "instruments.tsv")
    private val contracts get() = File(folder, "contracts.tsv")

    /** Blocks. Uses an old list if there is no new one. */
    @Throws(IOException::class)
    fun load(): List<Instrument> {
        val age = System.currentTimeMillis() - instruments.lastModified()
        if (!instruments.exists() || age !in 0..MAX_AGE.toMillis()) {
            try {
                download()
            } catch (e: IOException) {
                if (!instruments.exists()) throw e
            }
        }
        return instruments.readLines().mapNotNull(::instrument)
    }

    private fun download() {
        val lines = mutableListOf<String>()
        for (source in listOf("NSE", "BSE", "MCX", "global")) {
            val entries = fetch(source)
            entries.mapNotNullTo(lines) { it.toInstrument()?.toLine() }
            if (source == "MCX") saveContracts(entries)
        }
        // Several contracts belong to the same commodity.
        write(instruments, lines.distinct())
    }

    private fun saveContracts(entries: List<InstrumentEntry>) = write(
        contracts,
        entries.mapNotNull { it.toContract() }.map { listOf(it.symbol, it.lastDay, it.key).joinToString("\t") },
    )

    /** Blocks. The key of the contract of [symbol] that ends next, but not before [today]. */
    @Throws(IOException::class)
    internal fun contract(symbol: String, today: LocalDate): String {
        fun find() = if (!contracts.exists()) null else contracts.readLines()
            .map { it.split('\t') }.filter { it.size == 3 && it[0] == symbol }
            .map { FutureContract(it[0], LocalDate.parse(it[1]), it[2]) }
            .next(today)
        find()?.let { return it.key }
        saveContracts(fetch("MCX"))
        return find()?.key ?: throw IOException("No contract for $symbol")
    }

    private fun fetch(source: String): List<InstrumentEntry> =
        httpOpen("https://assets.upstox.com/market-quote/instruments/exchange/$source.json.gz") { parse(it) }

    /** Never leaves half a file behind. */
    private fun write(file: File, lines: List<String>) {
        if (lines.isEmpty()) throw IOException("The list is empty")
        folder.mkdirs()
        val part = File(folder, "${file.name}.part")
        part.writeText(lines.joinToString("\n"))
        if (!part.renameTo(file)) throw IOException("Couldn't save the list")
    }

    companion object {
        private val MAX_AGE = Duration.ofDays(7)

        private fun Instrument.toLine() = listOf(key, market.name, symbol, name).joinToString("\t")

        private fun instrument(line: String): Instrument? {
            val (key, market, symbol, name) = line.split('\t').takeIf { it.size == 4 } ?: return null
            return Instrument(
                key, symbol, name, StockMarket.entries.firstOrNull { it.name == market } ?: return null,
            )
        }

        /** Reads one entry after the other, because the whole list is too large for the memory. */
        @Throws(IOException::class)
        internal fun parse(input: InputStream): List<InstrumentEntry> {
            val buffered = BufferedInputStream(input)
            buffered.mark(2)
            val isZipped = buffered.read() == 0x1F && buffered.read() == 0x8B
            buffered.reset()
            val result = mutableListOf<InstrumentEntry>()
            try {
                JsonReader((if (isZipped) GZIPInputStream(buffered) else buffered).bufferedReader()).use { json ->
                    json.beginArray()
                    while (json.hasNext()) {
                        val fields = mutableMapOf<String, String>()
                        json.beginObject()
                        while (json.hasNext()) {
                            val name = json.nextName()
                            val isWanted = name in InstrumentEntry.FIELDS &&
                                (json.peek() == JsonToken.STRING || json.peek() == JsonToken.NUMBER)
                            if (isWanted) fields[name] = json.nextString()
                            else json.skipValue()
                        }
                        json.endObject()
                        InstrumentEntry(fields).takeIf { it.isUseful }?.let(result::add)
                    }
                    json.endArray()
                }
            } catch (e: IllegalStateException) {
                throw IOException("Unexpected list", e)
            }
            return result
        }
    }
}

/** An entry as it was sent. Most are bonds and options, which aren't [isUseful] here. */
internal class InstrumentEntry(private val fields: Map<String, String>) {
    private val segment get() = fields["segment"].orEmpty()
    private val type get() = fields["instrument_type"].orEmpty()
    private val key get() = fields["instrument_key"].orEmpty()
    private val symbol get() = fields["trading_symbol"].orEmpty()
    private val name get() = clean(fields["name"].orEmpty())
    private val shortName get() = fields["short_name"]?.let(::clean)?.ifEmpty { null } ?: name

    val isUseful: Boolean
        get() = key.isNotEmpty() && when (segment) {
            "NSE_EQ" -> type in NSE_SHARES
            "BSE_EQ" -> type in BSE_SHARES
            "MCX_FO" -> type == "FUT"
            "NSE_INDEX", "BSE_INDEX", "GLOBAL_INDEX", "GLOBAL_INDICATOR" -> true
            else -> false
        }

    fun toInstrument(): Instrument? = when (segment) {
        "NSE_EQ" -> Instrument(key, symbol, shortName, StockMarket.NSE)
        "BSE_EQ" -> Instrument(key, symbol, shortName, StockMarket.BSE)
        "NSE_INDEX" -> Instrument(key, symbol, name, StockMarket.NSE)
        "BSE_INDEX" -> Instrument(key, symbol, name, StockMarket.BSE)
        "MCX_FO" -> fields["asset_symbol"]?.let {
            Instrument(
                Instrument.FUTURE_PREFIX + it, it,
                name.lowercase().replaceFirstChar(Char::uppercase), StockMarket.MCX,
            )
        }
        // Their symbols are only made for computers.
        else -> Instrument(key, name, name, StockMarket.WORLD)
    }

    fun toContract(): FutureContract? {
        val end = fields["expiry"]?.toLongOrNull() ?: return null
        val lastDay = Instant.ofEpochMilli(end).atZone(ZoneId.of("Asia/Kolkata")).toLocalDate()
        return FutureContract(fields["asset_symbol"] ?: return null, lastDay, key)
    }

    companion object {
        val FIELDS = setOf(
            "segment", "instrument_type", "instrument_key", "trading_symbol", "name", "short_name",
            "asset_symbol", "expiry",
        )
        private val SPACES = Regex("\\s+")
        private fun clean(text: String) = text.replace(SPACES, " ").trim()

        private val NSE_SHARES = setOf("EQ", "BE", "BZ", "SM", "ST", "SZ", "IV", "RR")
        private val BSE_SHARES =
            setOf("A", "B", "E", "X", "XT", "T", "TS", "M", "MT", "MS", "Z", "ZP", "P", "IF")
    }
}

internal fun List<FutureContract>.next(today: LocalDate): FutureContract? =
    filter { it.lastDay >= today }.minByOrNull { it.lastDay }

/** What is offered before anything is typed. */
private val POPULAR = listOf(
    "NSE_INDEX|Nifty 50", "BSE_INDEX|SENSEX", "NSE_INDEX|Nifty Bank", "FUTURE|GOLD", "FUTURE|SILVER",
    "FUTURE|CRUDEOIL", "FUTURE|NATURALGAS", "FUTURE|COPPER", "GLOBAL_INDICATOR|USDINR", "GLOBAL_INDEX|SGX NIFTY",
    "GLOBAL_INDEX|^GSPC",
)

/** The best matches first. Spaces don't matter, so "crude oil" finds CRUDEOIL. */
internal fun List<Instrument>.search(query: String, max: Int = 60): List<Instrument> {
    val words = query.trim()
    if (words.isEmpty()) {
        val byKey = associateBy { it.key }
        return POPULAR.mapNotNull(byKey::get)
    }
    val symbol = words.replace(" ", "")
    fun rank(it: Instrument) = when {
        it.symbol.equals(symbol, ignoreCase = true) || it.symbol.equals(words, ignoreCase = true) -> 0
        it.symbol.startsWith(symbol, ignoreCase = true) -> 1
        it.name.startsWith(words, ignoreCase = true) -> 2
        it.name.contains(" $words", ignoreCase = true) -> 3
        it.symbol.contains(symbol, ignoreCase = true) || it.name.contains(words, ignoreCase = true) -> 4
        else -> 5
    }
    return map { it to rank(it) }.filter { it.second < 5 }
        .sortedWith(compareBy({ it.second }, { it.first.symbol.length }, { it.first.market }, { it.first.symbol }))
        .take(max).map { it.first }
}
