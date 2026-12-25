package example;

import org.junit.jupiter.api.Nested;
import org.tabletest.junit.Description;
import org.tabletest.junit.TableTest;

class GoogleJavaFormatAospStyleTest {

    @TableTest(
            """
            Scenario    | Amount
            Small order | 10
            Large order | 2500
            """)
    void pricesAnOrder(int amount) {
        // test implementation
    }

    @Description(
            """
            A discount applies from the limit.
            """)
    @TableTest(
            """
            Scenario        | Amount | Discount?
            Below the limit | 99     | 0
            At the limit    | 100    | 5
            """)
    void appliesTheDiscount(int amount, int discount) {
        // test implementation
    }

    @Nested
    class Refunds {

        @TableTest(
                """
                Scenario          | Days since purchase | Refunded?
                Inside the period | 30                  | true
                Past the period   | 31                  | false
                """)
        void refundsInsideThePeriod(int daysSincePurchase, boolean refunded) {
            // test implementation
        }
    }
}
