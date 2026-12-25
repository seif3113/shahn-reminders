package com.shahn.reminders.service;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class BillLoaderTest {

    @Test
    void shouldLoadDataAndRejectInvalidBills() {
        BillLoader loader = new BillLoader();

        BillLoader.LoadResult result = loader.load(Path.of("data"));

        assertEquals(10, result.customers().size());
        assertEquals(8, result.payments().size());
        assertEquals(26, result.linesRead());
        assertEquals(24, result.bills().size());
        assertEquals(List.of(
                "bills.csv line 14: unknown biller \"ELECTRICTY\"",
                "bills.csv line 23: amount must be more than 0"
        ), result.rejectedLines());
    }

    @Test
    void shouldRejectBadDateAndBadNumberAndKeepLoading(@TempDir Path dir) throws Exception {
        Files.writeString(dir.resolve("customers.csv"),
                "customerId,name,phone,optedOut\nC-01,Mostafa,01000000101,false\n");
        Files.writeString(dir.resolve("payments.csv"),
                "billId,paidOn,amountPiastres,channel\n");
        Files.writeString(dir.resolve("bills.csv"),
                """
                billId,customerId,biller,amountPiastres,dueDate
                B-1,C-01,WATER,5000,2026-12-20
                B-2,C-01,GAS,not-a-number,2026-12-20
                B-3,C-01,MOBILE,1000,2026-13-99
                B-4,C-01,ELECTRICITY,0,2026-12-20
                """);

        BillLoader.LoadResult result = new BillLoader().load(dir);

        assertEquals(4, result.linesRead());
        assertEquals(1, result.bills().size());
        assertEquals(3, result.rejectedLines().size());
        assertTrue(result.rejectedLines().get(0).startsWith("bills.csv line 3:"));
        assertTrue(result.rejectedLines().get(1).startsWith("bills.csv line 4:"));
        assertEquals("bills.csv line 5: amount must be more than 0", result.rejectedLines().get(2));
    }

    @Test
    void streamingBillsLoaderMatchesStandardLoader() {
        BillLoader loader = new BillLoader();

        BillLoader.LoadResult standard = loader.load(Path.of("data"));
        BillLoader.StreamedBills streamed = loader.loadBillsStreaming(Path.of("data/bills.csv"));

        assertEquals(standard.linesRead(), streamed.linesRead());
        assertEquals(standard.bills().findAll(), streamed.bills().findAll());
        assertEquals(standard.rejectedLines(), streamed.rejectedLines());
    }
}
