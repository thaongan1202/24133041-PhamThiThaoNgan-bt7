package vn.iotstar.configs;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

import org.springframework.boot.CommandLineRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import vn.iotstar.entity.Product;
import vn.iotstar.repository.ProductRepository;

@Configuration
public class DataInitializer {

	@Bean
	CommandLineRunner initProducts(ProductRepository productRepository) {
		return args -> {
			if (productRepository.count() == 0) {
				List<Product> samples = List.of(
						Product.builder().name("Laptop Dell XPS 15").price(new BigDecimal("35000000.00")).quantity(15)
								.description("Laptop mỏng nhẹ, màn hình OLED 3.5K, RAM 16GB, SSD 512GB")
								.createdAt(LocalDateTime.now()).build(),
						Product.builder().name("MacBook Air M3 13 inch").price(new BigDecimal("27990000.00")).quantity(20)
								.description("Chip Apple M3, RAM 16GB, SSD 256GB, pin 18 giờ")
								.createdAt(LocalDateTime.now()).build(),
						Product.builder().name("iPhone 16 Pro Max 256GB").price(new BigDecimal("34990000.00")).quantity(30)
								.description("Chip A18 Pro, màn hình 6.9 inch Super Retina XDR, Titan Sa Mạc")
								.createdAt(LocalDateTime.now()).build(),
						Product.builder().name("Samsung Galaxy S24 Ultra").price(new BigDecimal("29990000.00")).quantity(25)
								.description("Camera 200MP, bút S-Pen tích hợp, Galaxy AI")
								.createdAt(LocalDateTime.now()).build(),
						Product.builder().name("Điện thoại Oppo A6").price(new BigDecimal("8000000.00")).quantity(100)
								.description("Điện thoại Oppo A6 chính hãng, pin lớn 5000mAh")
								.createdAt(LocalDateTime.now()).build(),
						Product.builder().name("Tai nghe Sony WH-1000XM5").price(new BigDecimal("7990000.00")).quantity(40)
								.description("Chống ồn chủ động hàng đầu, pin 30 giờ")
								.createdAt(LocalDateTime.now()).build(),
						Product.builder().name("Chuột Logitech MX Master 3S").price(new BigDecimal("2490000.00")).quantity(50)
								.description("Cảm biến 8000 DPI, cuộn MagSpeed siêu êm")
								.createdAt(LocalDateTime.now()).build(),
						Product.builder().name("Bàn phím cơ Keychron K2 Pro").price(new BigDecimal("2650000.00")).quantity(35)
								.description("Hỗ trợ QMK/VIA, Bluetooth 5.1, Hot-swap")
								.createdAt(LocalDateTime.now()).build()
				);
				productRepository.saveAll(samples);
			}
		};
	}

}
