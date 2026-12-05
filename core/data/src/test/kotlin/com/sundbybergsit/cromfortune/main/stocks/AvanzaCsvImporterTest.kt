package com.sundbybergsit.cromfortune.main.stocks

import com.sundbybergsit.cromfortune.domain.TransactionAction
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.ByteArrayInputStream
import java.math.BigDecimal

class AvanzaCsvImporterTest {

    @Test
    fun `import - when avanza csv with supported buy and sell transactions - parses correctly`() {
        val csvContent = """
            Datum;Konto;Typ av transaktion;Värdepapper/beskrivning;Antal;Kurs;Belopp;Transaktionsvaluta;Courtage;Valutakurs;Instrumentvaluta;ISIN;Resultat
            2025-02-05;5011017;Köp;Cereno Scientific B;204;4,89;-1000,05;SEK;2,49;;SEK;SE0008241558;
            2025-01-25;5011017;Köp;SaltX Technology Holding B;100;18,0;-1800;SEK;10;;SEK;SE0005308541;
            2025-01-30;5011017;Sälj;SaltX Technology Holding B;-100;19,0;1900;SEK;10;;SEK;SE0005308541;100
        """.trimIndent()

        val importer = AvanzaCsvImporter()
        val result = importer.import(ByteArrayInputStream(csvContent.toByteArray()))
        val transactions = result.transactions

        assertEquals(3, transactions.size)

        val buyTx = transactions.find { it.symbol == "CRNO-B.ST" && it.action == TransactionAction.BUY }!!
        assertEquals("CRNO-B.ST", buyTx.symbol)
        assertEquals(BigDecimal("204"), buyTx.quantity)
        assertTrue(BigDecimal("4.89").compareTo(buyTx.unitPrice) == 0)
        assertTrue(BigDecimal("2.49").compareTo(buyTx.commissionFee) == 0)

        val sellTx = transactions.find { it.symbol == "SALT-B.ST" && it.action == TransactionAction.SELL }!!
        assertEquals("SALT-B.ST", sellTx.symbol)
        assertEquals(BigDecimal("100"), sellTx.quantity)
        assertTrue(BigDecimal("19.0").compareTo(sellTx.unitPrice) == 0)
        assertTrue(BigDecimal("10").compareTo(sellTx.commissionFee) == 0)
    }

    @Test
    fun `import - when file with various stocks like Nokia SBB Investor - parses successfully`() {
        val csvContent = """
            Datum;Konto;Typ av transaktion;Värdepapper/beskrivning;Antal;Kurs;Belopp;Transaktionsvaluta;Courtage;Valutakurs;Instrumentvaluta;ISIN;Resultat
            2024-12-19;5011017;Köp;Investor B;10;290,7;-2914;SEK;7,27;;SEK;SE0015811963;
            2024-01-01;5011017;Köp;Nokia;360;30;-10800;SEK;10;;SEK;FI0009000681;
            2024-06-17;5011017;Sälj;Nokia;-360;38,335;13766;SEK;35;;SEK;FI0009000681;-3689,55493
            2024-01-01;5011017;Köp;SBB Norden B;500;5;-2500;SEK;10;;SEK;SE0009554454;
            2024-07-26;5011017;Sälj;SBB Norden B;-500;6,6;3292;SEK;8;;SEK;SE0009554454;146,334452
        """.trimIndent()

        val importer = AvanzaCsvImporter()
        val result = importer.import(ByteArrayInputStream(csvContent.toByteArray()))

        assertFalse(result.transactions.isEmpty())
        assertEquals(5, result.transactions.size)
    }

    @Test
    fun `import - when multiple purchases on same day - aggregates quantity weighted average price and courtage`() {
        val csvContent = """
            Datum;Konto;Typ av transaktion;Värdepapper/beskrivning;Antal;Kurs;Belopp;Transaktionsvaluta;Courtage;Valutakurs;Instrumentvaluta;ISIN;Resultat
            2025-02-05;5011017;Köp;Cereno Scientific B;100;4,00;-400,00;SEK;2,00;;SEK;SE0008241558;
            2025-02-05;5011017;Köp;Cereno Scientific B;100;4,00;-400,00;SEK;2,00;;SEK;SE0008241558;
            2025-02-05;5011017;Köp;Cereno Scientific B;100;6,00;-600,00;SEK;3,00;;SEK;SE0008241558;
        """.trimIndent()

        val importer = AvanzaCsvImporter()
        val result = importer.import(ByteArrayInputStream(csvContent.toByteArray()))
        val transactions = result.transactions

        assertEquals(1, transactions.size)

        val buyTx = transactions[0]
        assertEquals(TransactionAction.BUY, buyTx.action)
        assertEquals("CRNO-B.ST", buyTx.symbol)
        assertEquals(BigDecimal("300"), buyTx.quantity) // 100 + 100 + 100 = 300
        assertTrue(BigDecimal("7.00").compareTo(buyTx.commissionFee) == 0) // 2 + 2 + 3 = 7
    }

    @Test
    fun `import - when fractional stock payout transaction - ignores it`() {
        val csvContent = """
            Datum;Konto;Typ av transaktion;Värdepapper/beskrivning;Antal;Kurs;Belopp;Transaktionsvaluta;Courtage;Valutakurs;Instrumentvaluta;ISIN;Resultat
            2025-01-24;5011017;Utbokning fraktioner;Embracer Group B;-0,833333;197,029131;;;;;SEK;SE0023615885;-280,495105
            2025-01-24;Aktier (Högrisk);Utdelning värdepapper;Embracer Group B;0,833333;;;;;;;SE0023615885;
        """.trimIndent()

        val result = AvanzaCsvImporter().import(ByteArrayInputStream(csvContent.toByteArray()))

        assertTrue(result.transactions.isEmpty())
        assertTrue(result.errors.isEmpty())
    }

    @Test
    fun `import - when dividend transaction - parses correctly`() {
        val csvContent = """
            Datum;Konto;Typ av transaktion;Värdepapper/beskrivning;Antal;Kurs;Belopp;Transaktionsvaluta;Courtage;Valutakurs;Instrumentvaluta;ISIN;Resultat
            2025-01-16;5011017;Utdelning;Occidental Petroleum;6;0,22;14,72;SEK;;;USD;US6745991058;
        """.trimIndent()

        val importer = AvanzaCsvImporter()
        val result = importer.import(ByteArrayInputStream(csvContent.toByteArray()))
        val transactions = result.transactions

        assertEquals(1, transactions.size)

        val dividendTx = transactions[0]
        assertEquals(TransactionAction.DIVIDEND, dividendTx.action)
        assertEquals("OXY", dividendTx.symbol)
        assertEquals(BigDecimal("6"), dividendTx.quantity)
        assertTrue(BigDecimal("0.22").compareTo(dividendTx.unitPrice) == 0)
        assertEquals(BigDecimal("0"), dividendTx.commissionFee)
    }

    @Test
    fun `import - when invalid csv format without required headers - throws IllegalArgumentException`() {
        val invalidCsv = """
            Felaktig;Kolumn;Rubrik
            1,2,3
        """.trimIndent()

        val importer = AvanzaCsvImporter()
        assertThrows(IllegalArgumentException::class.java) {
            importer.import(ByteArrayInputStream(invalidCsv.toByteArray()))
        }
    }

    @Test
    fun `import - when avanza csv with reverse split transactions - parses correctly`() {
        val csvContent = """
            Datum;Konto;Typ av transaktion;Värdepapper/beskrivning;Antal;Kurs;Belopp;Transaktionsvaluta;Courtage;Valutakurs;Instrumentvaluta;ISIN;Resultat
            2025-12-17;5011017;Split inlägg värdepapper;Norwegian Air Shuttle;70;48,3245;;;;;SEK;NO0010196140;
            2025-12-17;5011017;Split uttag värdepapper;NAS;-7000;0,483245;;;;;SEK;NO9990196140;
        """.trimIndent()

        val importer = AvanzaCsvImporter()
        val result = importer.import(ByteArrayInputStream(csvContent.toByteArray()))
        val splits = result.splits

        assertEquals(1, splits.size)

        val split1 = splits[0]
        assertTrue(split1.reverse)
        assertEquals("NAS.OL", split1.name)
        assertEquals(100, split1.quantity)
    }

    @Test
    fun `import - when avanza csv with split transactions - parses correctly`() {
        val csvContent = """
            Datum;Konto;Typ av transaktion;Värdepapper/beskrivning;Antal;Kurs;Belopp;Transaktionsvaluta;Courtage;Valutakurs;Instrumentvaluta;ISIN;Resultat
            2025-02-05;5011017;Split nytt värdepapper;Cereno Scientific B;2;;;;;;SEK;SE0008241558;
            2025-02-06;5011017;Split nytt värdepapper;Cereno Scientific B;-5;;;;;;SEK;SE0008241558;
        """.trimIndent()

        val importer = AvanzaCsvImporter()
        val result = importer.import(ByteArrayInputStream(csvContent.toByteArray()))
        val splits = result.splits

        assertEquals(2, splits.size)

        val split1 = splits.find { it.quantity == 2 }!!
        assertTrue(split1.reverse)
        assertEquals("CRNO-B.ST", split1.name)

        val split2 = splits.find { it.quantity == 5 }!!
        assertFalse(split2.reverse)
        assertEquals("CRNO-B.ST", split2.name)
    }

    @Test
    fun `import - when avanza csv with rensning av vardepapper - parses correctly with synthetic buy and sell transaction`() {
        val csvContent = """
            Datum;Konto;Typ av transaktion;Värdepapper/beskrivning;Antal;Kurs;Belopp;Transaktionsvaluta;Courtage;Valutakurs;Instrumentvaluta;ISIN;Resultat
            2025-02-05;5011017;Rensning av värdepapper;Azelio;-1000;;;;;;SEK;;SE0012229920;
        """.trimIndent()

        val importer = AvanzaCsvImporter()
        val result = importer.import(ByteArrayInputStream(csvContent.toByteArray()))
        val transactions = ChronologicalBalanceValidator.ensureChronologicalBalance(result.transactions)

        assertEquals(2, transactions.size)

        val buyTx = transactions.find { it.action == TransactionAction.BUY }!!
        assertEquals("AZELIO.ST", buyTx.symbol)
        assertEquals(BigDecimal("1000"), buyTx.quantity)
        assertTrue(BigDecimal.ZERO.compareTo(buyTx.unitPrice) == 0)

        val sellTx = transactions.find { it.action == TransactionAction.SELL }!!
        assertEquals("AZELIO.ST", sellTx.symbol)
        assertEquals(BigDecimal("1000"), sellTx.quantity)
        assertTrue(BigDecimal.ZERO.compareTo(sellTx.unitPrice) == 0)
    }

    @Test
    fun `import - when avanza csv with azelio corporate actions and rensning - parses correctly`() {
        val csvContent = """
            Datum;Konto;Typ av transaktion;Värdepapper/beskrivning;Antal;Kurs;Belopp;Transaktionsvaluta;Courtage;Valutakurs;Instrumentvaluta;ISIN;Resultat
            2022-10-03;5011017;Tilldelning nyemission;AZELIO AB UR;500;;;;;;SEK;SE0018716573;
            2022-10-18;5011017;Teckning inlägg;AZELIO AB BTU;125;10,36;;;;;SEK;SE0018716581;
            2023-03-15;5011017;Byte;AZELIO AB;125;;;;;;SEK;SE0011973940;
            2026-01-27;5011017;Rensning av värdepapper;Azelio AB i konkurs;-125;;;;;;;SE0011973940;
        """.trimIndent()

        val importer = AvanzaCsvImporter()
        val result = importer.import(ByteArrayInputStream(csvContent.toByteArray()))
        val transactions = result.transactions

        assertFalse(transactions.isEmpty())
        assertEquals("AZELIO.ST", transactions.first().symbol)
    }

    @Test
    fun `import - when avanza csv with paired split for norwegian air shuttle - parses correctly`() {
        val csvContent = """
            Datum;Konto;Typ av transaktion;Värdepapper/beskrivning;Antal;Kurs;Belopp;Transaktionsvaluta;Courtage;Valutakurs;Instrumentvaluta;ISIN;Resultat
            2020-11-24;5011017;Köp;Norwegian Air Shuttle;7000;0,48;-3360;SEK;38;0,96;NOK;NO0010196140;
            2020-12-17;5011017;Split inlägg värdepapper;Norwegian Air Shuttle;70;48,32;;;;;SEK;NO0010196140;
            2020-12-17;5011017;Split uttag värdepapper;NAS;-7000;0,48;;;;;SEK;NO9990196140;
            2020-12-22;5011017;Sälj;Norwegian Air Shuttle;-70;62,8;-4396;SEK;37;0,95;NOK;NO0010196140;
        """.trimIndent()

        val importer = AvanzaCsvImporter()
        val result = importer.import(ByteArrayInputStream(csvContent.toByteArray()))
        assertEquals(1, result.splits.size)
        assertTrue(result.splits[0].reverse)
        assertEquals(100, result.splits[0].quantity)
    }

    @Test
    fun `import - when existing transactions up to date - filters out existing transactions and prevents duplicates`() {
        val csvContent = """
            Datum;Konto;Typ av transaktion;Värdepapper/beskrivning;Antal;Kurs;Belopp;Transaktionsvaluta;Courtage;Valutakurs;Instrumentvaluta;ISIN;Resultat
            2025-02-05;5011017;Köp;Cereno Scientific B;204;4,89;-1000,05;SEK;2,49;;SEK;SE0008241558;
            2025-02-10;5011017;Köp;Cereno Scientific B;100;5,00;-500,00;SEK;1,00;;SEK;SE0008241558;
        """.trimIndent()

        val matchedAsset = com.sundbybergsit.cromfortune.domain.AssetCatalog.findBySymbol(com.sundbybergsit.cromfortune.domain.AssetType.STOCK, "CRNO-B.ST")!!
        val existingTx = com.sundbybergsit.cromfortune.domain.AssetTransaction(
            assetId = matchedAsset.id,
            assetType = matchedAsset.type,
            symbol = matchedAsset.symbol,
            displayName = matchedAsset.displayName,
            quoteCurrencyCode = matchedAsset.quoteCurrency.currencyCode,
            action = TransactionAction.BUY,
            dateInMillis = java.time.LocalDate.parse("2025-02-05").atStartOfDay(java.time.ZoneId.systemDefault()).toInstant().toEpochMilli(),
            unitPrice = BigDecimal("4.89"),
            quantity = BigDecimal("204")
        )

        val importer = AvanzaCsvImporter()
        val result = importer.import(ByteArrayInputStream(csvContent.toByteArray()), existingTransactions = listOf(existingTx))
        val transactions = result.transactions

        assertEquals(1, transactions.size)
        assertEquals(java.time.LocalDate.parse("2025-02-10").atStartOfDay(java.time.ZoneId.systemDefault()).toInstant().toEpochMilli(), transactions[0].dateInMillis)
    }

    @Test
    fun `import - when stock does not exist in app at all - all transactions are imported`() {
        val csvContent = """
            Datum;Konto;Typ av transaktion;Värdepapper/beskrivning;Antal;Kurs;Belopp;Transaktionsvaluta;Courtage;Valutakurs;Instrumentvaluta;ISIN;Resultat
            2025-02-05;5011017;Köp;Cereno Scientific B;204;4,89;-1000,05;SEK;2,49;;SEK;SE0008241558;
            2025-02-10;5011017;Köp;Cereno Scientific B;100;5,00;-500,00;SEK;1,00;;SEK;SE0008241558;
        """.trimIndent()

        val otherAsset = com.sundbybergsit.cromfortune.domain.AssetCatalog.findBySymbol(com.sundbybergsit.cromfortune.domain.AssetType.STOCK, "ASSA-B.ST")!!
        val existingTx = com.sundbybergsit.cromfortune.domain.AssetTransaction(
            assetId = otherAsset.id,
            assetType = otherAsset.type,
            symbol = otherAsset.symbol,
            displayName = otherAsset.displayName,
            quoteCurrencyCode = otherAsset.quoteCurrency.currencyCode,
            action = TransactionAction.BUY,
            dateInMillis = java.time.LocalDate.parse("2025-02-05").atStartOfDay(java.time.ZoneId.systemDefault()).toInstant().toEpochMilli(),
            unitPrice = BigDecimal("30"),
            quantity = BigDecimal("100")
        )

        val importer = AvanzaCsvImporter()
        val result = importer.import(ByteArrayInputStream(csvContent.toByteArray()), existingTransactions = listOf(existingTx))
        val transactions = result.transactions

        assertEquals(2, transactions.size)
    }

    @Test
    fun `import - when avanza csv with Embracer transactions - parses correctly`() {
        val csvContent = """
            Datum;Konto;Typ av transaktion;Värdepapper/beskrivning;Antal;Kurs;Belopp;Transaktionsvaluta;Courtage;Valutakurs;Instrumentvaluta;ISIN;Resultat
            2023-05-24;5011017;Köp;Embracer Group B;50;24;-1203;SEK;3;;SEK;SE0016828511;
        """.trimIndent()

        val importer = AvanzaCsvImporter()
        val result = importer.import(ByteArrayInputStream(csvContent.toByteArray()))
        val transactions = result.transactions

        assertEquals(1, transactions.size)
        val tx = transactions[0]
        assertEquals("EMBRAC-B.ST", tx.symbol)
        assertEquals(TransactionAction.BUY, tx.action)
        assertEquals(BigDecimal("50"), tx.quantity)
        assertTrue(BigDecimal("24").compareTo(tx.unitPrice) == 0)
    }

    @Test
    fun `import - when avanza exports trailing zero decimals for whole shares - parses correctly`() {
        val csvContent = """
            Datum;Konto;Typ av transaktion;Värdepapper/beskrivning;Antal;Kurs;Belopp;Transaktionsvaluta;Courtage;Valutakurs;Instrumentvaluta;ISIN;Resultat
            2023-05-24;5011017;Köp;Embracer Group B;50,000000;24;-1203;SEK;3;;SEK;SE0016828511;
        """.trimIndent()

        val result = AvanzaCsvImporter().import(ByteArrayInputStream(csvContent.toByteArray()))

        assertTrue(result.errors.isEmpty())
        assertEquals(1, result.transactions.size)
        assertEquals(BigDecimal("50"), result.transactions.single().quantity)
    }

    @Test
    fun `import - when Avanza distributes shares - records a zero price buy`() {
        val csvContent = """
            Datum;Konto;Typ av transaktion;Värdepapper/beskrivning;Antal;Kurs;Belopp;Transaktionsvaluta;Courtage;Valutakurs;Instrumentvaluta;ISIN;Resultat
            2025-02-04;Aktier (Högrisk);Utdelning värdepapper;Asmodee;7;;;;;;;SE0023615638;
            2025-02-03;Aktier (Högrisk);Köp;Asmodee;2;50;-100;SEK;;;SEK;SE0023615638;
        """.trimIndent()

        val result = AvanzaCsvImporter().import(ByteArrayInputStream(csvContent.toByteArray()))

        assertTrue(result.errors.isEmpty())
        assertEquals(2, result.transactions.size)
        val distribution = result.transactions.maxBy { it.dateInMillis }
        assertEquals("ASMDEE-B.ST", distribution.symbol)
        assertEquals(TransactionAction.BUY, distribution.action)
        assertEquals(BigDecimal("7"), distribution.quantity)
        assertEquals(0, distribution.unitPrice.signum())
        assertEquals(0, distribution.commissionFee.signum())
    }

    @Test
    fun `import - when Alleima shares are distributed and sold - imports both transactions`() {
        val csvContent = """
            Datum;Konto;Typ av transaktion;Värdepapper/beskrivning;Antal;Kurs;Belopp;Transaktionsvaluta;Courtage;Valutakurs;Instrumentvaluta;ISIN;Resultat
            2022-09-01;5011017;Sälj;Alleima;-5;41;204;SEK;1;;SEK;SE0017615644;-31,092
            2022-08-26;5011017;Utdelning värdepapper;Alleima;5;;;;;;;SE0017615644;
        """.trimIndent()

        val result = AvanzaCsvImporter().import(ByteArrayInputStream(csvContent.toByteArray()))

        assertTrue(result.errors.isEmpty())
        assertEquals(2, result.transactions.size)
        val (buy, sell) = result.transactions.sortedBy { it.dateInMillis }
        assertEquals("ALLEI.ST", buy.symbol)
        assertEquals("ALLEI.ST", sell.symbol)
        assertEquals(TransactionAction.BUY, buy.action)
        assertEquals(TransactionAction.SELL, sell.action)
        assertEquals(BigDecimal("5"), buy.quantity)
        assertEquals(BigDecimal("5"), sell.quantity)
        assertEquals(0, buy.unitPrice.signum())
        assertEquals(0, buy.commissionFee.signum())
        assertEquals(0, BigDecimal("41").compareTo(sell.unitPrice))
        assertEquals(0, BigDecimal.ONE.compareTo(sell.commissionFee))
    }

    @Test
    fun `import - when avanza csv with Coffee Stain transactions - parses correctly`() {
        val csvContent = """
            Datum;Konto;Typ av transaktion;Värdepapper/beskrivning;Antal;Kurs;Belopp;Transaktionsvaluta;Courtage;Valutakurs;Instrumentvaluta;ISIN;Resultat
            2026-06-01;5011017;Köp;Coffee Stain Holding B;20;100;-2000;SEK;5;;SEK;;
        """.trimIndent()

        val importer = AvanzaCsvImporter()
        val result = importer.import(ByteArrayInputStream(csvContent.toByteArray()))
        val transactions = result.transactions

        assertEquals(1, transactions.size)
        val tx = transactions[0]
        assertEquals("COFFEE-B.ST", tx.symbol)
        assertEquals(TransactionAction.BUY, tx.action)
        assertEquals(BigDecimal("20"), tx.quantity)
        assertTrue(BigDecimal("100").compareTo(tx.unitPrice) == 0)
    }

    @Test
    fun `import - when avanza csv with Embracer split transactions - parses correctly`() {
        val csvContent = """
            Datum;Konto;Typ av transaktion;Värdepapper/beskrivning;Antal;Kurs;Belopp;Transaktionsvaluta;Courtage;Valutakurs;Instrumentvaluta;ISIN;Resultat
            2021-09-28;5011017;Split värdepapper;Embracer Group B;56;92,139285;;;;;SEK;SE0016828511;
            2021-09-28;5011017;Split värdepapper;Embracer Group B;-28;184,278571;;;;;SEK;SE0013121589;
        """.trimIndent()

        val importer = AvanzaCsvImporter()
        val result = importer.import(ByteArrayInputStream(csvContent.toByteArray()))
        val splits = result.splits

        assertEquals(1, splits.size)
        val split1 = splits[0]
        assertFalse(split1.reverse)
        assertEquals("EMBRAC-B.ST", split1.name)
        assertEquals(2, split1.quantity)
    }

}
