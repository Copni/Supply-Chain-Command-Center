package com.example.SolvanaPharma;

import com.example.SolvanaPharma.batch.Batch;
import com.example.SolvanaPharma.batch.BatchStatus;
import com.example.SolvanaPharma.order.Order;
import com.example.SolvanaPharma.product.Product;
import com.example.SolvanaPharma.shipment.Shipment;
import com.example.SolvanaPharma.shipment.TransportMode;
import com.example.SolvanaPharma.site.Client;
import com.example.SolvanaPharma.site.ClientType;
import com.example.SolvanaPharma.site.DistributionCenter;
import com.example.SolvanaPharma.site.Region;
import com.example.SolvanaPharma.stock.MovementType;
import com.example.SolvanaPharma.stock.Stock;
import com.example.SolvanaPharma.stock.StockMovement;
import com.example.SolvanaPharma.user.Role;
import com.example.SolvanaPharma.user.User;
import com.example.SolvanaPharma.user.UserStatus;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceException;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@SpringBootTest(properties = {
	"spring.datasource.url=${SOLVANA_TEST_JDBC_URL:jdbc:h2:mem:solvana-test;MODE=PostgreSQL}",
	"spring.datasource.username=${SOLVANA_TEST_DB_USER:sa}",
	"spring.datasource.password=${SOLVANA_TEST_DB_PASSWORD:}",
	"spring.jpa.hibernate.ddl-auto=validate"
})
class SolvanaPharmaApplicationTests {

	@Autowired
	private EntityManager entityManager;

	@Test
	void contextLoads() {
	}

	@Test
	@Transactional
	void persistsTheSameBatchAtTwoSitesAndTracesTheShipmentAndReceipt() {
		Region region = new Region("North");
		entityManager.persist(region);
		DistributionCenter origin = new DistributionCenter("North hub", null, null, null, true, 100, true);
		origin.setRegion(region);
		entityManager.persist(origin);
		Client destination = new Client("North pharmacy", null, null, null, true, ClientType.PHARMACY);
		destination.setRegion(region);
		entityManager.persist(destination);
		User planner = new User("Planner", "Test", "planner@example.test", "test-only", null,
				Role.REGIONAL_PLANNER, UserStatus.ACTIVE);
		planner.setRegion(region);
		entityManager.persist(planner);
		Product product = new Product("Demo product", "T-PRODUCT", false);
		entityManager.persist(product);
		Batch batch = new Batch("Demo batch", "T-BATCH", LocalDate.of(2028, 1, 1), BatchStatus.AVAILABLE, product);
		entityManager.persist(batch);
		Stock atOrigin = new Stock(18, null, origin, batch);
		atOrigin.setReservedQuantity(3);
		entityManager.persist(atOrigin);
		Stock atDestination = new Stock(3, null, destination, batch);
		entityManager.persist(atDestination);

		TransportMode mode = new TransportMode();
		entityManager.persist(mode);
		Order order = new Order();
		order.setDestination(destination);
		order.addLine(product, 3, null);
		Shipment shipment = new Shipment();
		shipment.setOrigin(origin);
		shipment.setDestination(destination);
		shipment.setTransportMode(mode);
		shipment.addLine(batch, 3);
		order.addShipment(shipment);
		entityManager.persist(order);
		StockMovement receipt = new StockMovement(atDestination, planner, MovementType.IN, 3, "Delivery",
				LocalDateTime.of(2027, 1, 2, 10, 0));
		entityManager.persist(receipt);

		entityManager.flush();
		entityManager.clear();

		assertThat(entityManager.find(Stock.class, atOrigin.getIdStock()).getReservedQuantity()).isEqualTo(3);
		Shipment storedShipment = entityManager.find(Shipment.class, shipment.getId());
		assertThat(storedShipment.getOrigin().getIdSite()).isEqualTo(origin.getIdSite());
		assertThat(storedShipment.getLines()).singleElement().satisfies(line -> {
			StockMovement storedReceipt = entityManager.find(StockMovement.class, receipt.getId());
			assertThat(line.getBatch().getIdBatch()).isEqualTo(storedReceipt.getStock().getBatch().getIdBatch());
			assertThat(line.getQuantity()).isEqualTo(storedReceipt.getQuantity());
		});
		assertThat(entityManager.find(Order.class, order.getId()).getLines()).singleElement()
				.satisfies(line -> assertThat(line.getProduct().getIdProduct()).isEqualTo(product.getIdProduct()));
		assertThat(entityManager.find(User.class, planner.getIdUser()).getRegion().getId()).isEqualTo(region.getId());
		assertThatThrownBy(() -> {
			entityManager.persist(new Stock(1, null,
					entityManager.getReference(Client.class, destination.getIdSite()),
					entityManager.getReference(Batch.class, batch.getIdBatch())));
			entityManager.flush();
		}).isInstanceOf(PersistenceException.class)
				.satisfies(failure -> assertThat(failure.getMessage()).containsIgnoringCase("uk_stock_site_batch"));
	}

}
