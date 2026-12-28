package com.example.SolvanaPharma.fixtures;

import com.example.SolvanaPharma.batch.BatchStatus;
import com.example.SolvanaPharma.order.Order;
import com.example.SolvanaPharma.order.OrderStatus;
import com.example.SolvanaPharma.shipment.Shipment;
import com.example.SolvanaPharma.shipment.ShipmentStatus;
import com.example.SolvanaPharma.stock.MovementType;
import com.example.SolvanaPharma.stock.Stock;
import com.example.SolvanaPharma.stock.StockMovement;
import com.example.SolvanaPharma.user.Role;
import com.example.SolvanaPharma.user.User;
import com.example.SolvanaPharma.user.UserStatus;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;

import static com.example.SolvanaPharma.fixtures.S3DemoData.mockReads;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.verify;

class S3DemoDataTests {
    private S3DemoData data;

    @BeforeEach
    void setUp() {
        data = S3DemoData.create();
    }

    @Test
    void providesAccountsWithTheAssociationsNeededForTheirRoles() {
        var users = mockReads(data.users(), User::getIdUser);

        assertThat(users.findAll()).extracting(User::getRole)
                .contains(Role.ADMIN, Role.REGIONAL_PLANNER, Role.PHARMACIST, Role.QUALITY, Role.SUPPLIER, Role.PARTNER);
        assertThat(users.findById(2)).hasValueSatisfying(planner ->
                assertThat(planner.getRegion().getName()).isEqualTo("Demo North"));
        assertThat(users.findById(4)).hasValueSatisfying(pharmacist ->
                assertThat(pharmacist.getSite().getName()).isEqualTo("Demo North Pharmacy"));
        assertThat(users.findById(8)).hasValueSatisfying(supplier ->
                assertThat(supplier.getSupplier().getCodeOff()).isEqualTo("SUP-NORTH"));
        assertThat(users.findById(10)).hasValueSatisfying(inactive ->
                assertThat(inactive.getStatus()).isEqualTo(UserStatus.INACTIVE));
        assertThat(users.findById(99)).isEmpty();
        verify(users).findById(99);
    }

    @Test
    void providesNearExpiryLowStockAndBlockedBatchesAtTheFixtureDate() {
        var stocks = mockReads(data.stocks(), Stock::getIdStock);
        LocalDate today = LocalDate.now(data.clock());

        assertThat(stocks.findById(7)).hasValueSatisfying(stock ->
                assertThat(stock.getBatch().getExpiryDate()).isEqualTo(today.plusDays(7)));
        assertThat(stocks.findById(8)).hasValueSatisfying(stock ->
                assertThat(stock.getQuantity()).isLessThan(stock.getThreshold()));
        assertThat(stocks.findAll()).extracting(stock -> stock.getBatch().getStatus())
                .contains(BatchStatus.AVAILABLE, BatchStatus.EXPIRED, BatchStatus.QUARANTINE, BatchStatus.RECALLED);
    }

    @Test
    void linksARefrigeratedShipmentToItsOrderAndReservedStock() {
        var orders = mockReads(data.orders(), Order::getId);
        var shipments = mockReads(data.shipments(), Shipment::getId);
        var stocks = mockReads(data.stocks(), Stock::getIdStock);

        Order awaitingPlanning = orders.findById(1).orElseThrow();
        Shipment planned = shipments.findById(1).orElseThrow();
        Stock reserved = stocks.findById(4).orElseThrow();

        assertThat(awaitingPlanning.getStatus()).isEqualTo(OrderStatus.CONFIRMED);
        assertThat(awaitingPlanning.getShipments()).isEmpty();
        assertThat(planned.getOrder()).isSameAs(orders.findById(2).orElseThrow());
        assertThat(planned.getStatus()).isEqualTo(ShipmentStatus.PLANNED);
        assertThat(planned.getTransportMode().getColdChain()).isTrue();
        assertThat(planned.getLines()).singleElement().satisfies(line -> {
            assertThat(line.getBatch()).isSameAs(reserved.getBatch());
            assertThat(line.getBatch().getProduct().getTemperatureSensitive()).isTrue();
            assertThat(line.getQuantity()).isEqualTo(reserved.getReservedQuantity()).isEqualTo(6);
        });

        Shipment incoming = shipments.findById(5).orElseThrow();
        assertThat(incoming.getStatus()).isEqualTo(ShipmentStatus.PLANNED);
        assertThat(stocks.findAll()).noneMatch(stock -> stock.getSite() == incoming.getDestination());
    }

    @Test
    void preservesReceiptHistoryForAHospitalWithZeroOnHand() {
        var stocks = mockReads(data.stocks(), Stock::getIdStock);
        var shipments = mockReads(data.shipments(), Shipment::getId);
        var movements = mockReads(data.movements(), StockMovement::getId);

        Stock hospitalStock = stocks.findById(3).orElseThrow();
        Shipment delivered = shipments.findById(4).orElseThrow();
        StockMovement receipt = movements.findById(5).orElseThrow();

        assertThat(hospitalStock.getQuantity()).isZero();
        assertThat(delivered.getStatus()).isEqualTo(ShipmentStatus.DELIVERED);
        assertThat(delivered.getDestination()).isSameAs(hospitalStock.getSite());
        assertThat(receipt.getStock()).isSameAs(hospitalStock);
        assertThat(receipt.getType()).isEqualTo(MovementType.IN);
        assertThat(delivered.getLines()).singleElement().satisfies(line -> {
            assertThat(line.getBatch()).isSameAs(hospitalStock.getBatch());
            assertThat(line.getQuantity()).isEqualTo(receipt.getQuantity()).isEqualTo(12);
        });
        assertThat(stocks.findAll()).filteredOn(stock -> stock.getBatch() == hospitalStock.getBatch())
                .extracting(Stock::getQuantity).containsExactlyInAnyOrder(40, 4, 0);
    }

    @Test
    void createsIndependentEntitiesForEachTestFixture() {
        var firstStock = mockReads(data.stocks(), Stock::getIdStock).findById(1).orElseThrow();
        firstStock.setQuantity(1);

        var next = S3DemoData.create();
        var nextStock = mockReads(next.stocks(), Stock::getIdStock).findById(1).orElseThrow();

        assertThat(nextStock).isNotSameAs(firstStock);
        assertThat(nextStock.getQuantity()).isEqualTo(40);
    }
}
