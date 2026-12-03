package vn.iotstar.services.impl;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardCopyOption;
import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import lombok.RequiredArgsConstructor;
import vn.iotstar.dto.ProductDTO;
import vn.iotstar.entity.Product;
import vn.iotstar.entity.ProductImage;
import vn.iotstar.mapper.ProductMapper;
import vn.iotstar.repository.ProductImageRepository;
import vn.iotstar.repository.ProductRepository;
import vn.iotstar.services.ProductService;

@Service
@RequiredArgsConstructor
@Transactional
public class ProductServiceImpl implements ProductService {

	private final ProductRepository productRepository;
	private final ProductMapper productMapper;
	private final ProductImageRepository imageRepository;

	private final Path uploadDir = Paths.get("uploads/products");

	// =====================================================
	// SEARCH + PAGINATION
	// =====================================================
	@Override
	@Transactional(readOnly = true)
	public Page<ProductDTO> findAll(String keyword, int page, int size) {
		Pageable pageable = PageRequest.of(page, size, Sort.by("id").descending());
		Page<Product> products;

		if (keyword == null || keyword.isBlank()) {
			products = productRepository.findAll(pageable);
		} else {
			products = productRepository.findByNameContainingIgnoreCase(keyword.trim(), pageable);
		}

		return products.map(productMapper::toDTO);
	}

	// =====================================================
	// FIND BY ID
	// =====================================================
	@Override
	@Transactional(readOnly = true)
	public ProductDTO findById(Long id) {
		Product product = productRepository.findById(id)
				.orElseThrow(() -> new RuntimeException("Không tìm thấy sản phẩm"));
		return productMapper.toDTO(product);
	}

	// =====================================================
	// CREATE
	// =====================================================
	@Override
	public ProductDTO create(ProductDTO dto) {
		try {
			// DTO -> Entity
			Product product = productMapper.toEntity(dto);

			// Lưu Product trước
			Product saved = productRepository.save(product);

			// Upload nhiều ảnh
			saveImages(saved, dto.getImageFiles());

			// Lưu quan hệ ProductImage
			Product result = productRepository.save(saved);

			// Entity -> DTO
			return productMapper.toDTO(result);
		} catch (IOException e) {
			throw new RuntimeException("Không thể upload hình ảnh", e);
		}
	}

	// =====================================================
	// UPDATE
	// =====================================================
	@Override
	public ProductDTO update(Long id, ProductDTO dto) {
		try {
			Product product = productRepository.findById(id)
					.orElseThrow(() -> new RuntimeException("Không tìm thấy sản phẩm"));

			// Update Product
			productMapper.updateEntity(dto, product);

			// Upload ảnh mới
			saveImages(product, dto.getImageFiles());

			Product updated = productRepository.save(product);

			return productMapper.toDTO(updated);
		} catch (IOException e) {
			throw new RuntimeException("Không thể upload hình ảnh", e);
		}
	}

	// =====================================================
	// SAVE ONE IMAGE
	// =====================================================
	@Override
	public String saveImage(MultipartFile file) throws IOException {
		if (file == null || file.isEmpty()) {
			return null;
		}

		// Tạo thư mục nếu chưa tồn tại
		Files.createDirectories(uploadDir);

		String originalName = file.getOriginalFilename();
		String extension = "";
		if (originalName != null && originalName.contains(".")) {
			extension = originalName.substring(originalName.lastIndexOf("."));
		}

		// Tạo tên file duy nhất
		String fileName = UUID.randomUUID().toString() + extension;
		Path target = uploadDir.resolve(fileName);

		try (InputStream inputStream = file.getInputStream()) {
			Files.copy(inputStream, target, StandardCopyOption.REPLACE_EXISTING);
		}

		return fileName;
	}

	// =====================================================
	// SAVE MULTIPLE IMAGES
	// =====================================================
	@Override
	public void saveImages(Product product, List<MultipartFile> files) throws IOException {
		if (files == null || files.isEmpty()) {
			return;
		}

		int currentOrder = product.getImages().size();

		for (MultipartFile file : files) {
			if (file == null || file.isEmpty()) {
				continue;
			}

			String fileName = saveImage(file);
			boolean isPrimary = product.getImages().isEmpty();

			ProductImage image = ProductImage.builder()
					.product(product)
					.imageUrl(fileName)
					.primary(isPrimary)
					.displayOrder(currentOrder++)
					.createdAt(LocalDateTime.now())
					.build();

			product.getImages().add(image);
		}
	}

	// =====================================================
	// DELETE PRODUCT
	// =====================================================
	@Override
	public void delete(Long id) {
		Product product = productRepository.findById(id)
				.orElseThrow(() -> new RuntimeException("Không tìm thấy sản phẩm"));

		// 1. Xóa file vật lý
		if (product.getImages() != null) {
			for (ProductImage image : product.getImages()) {
				deleteFile(image.getImageUrl());
			}
		}

		// 2. Xóa Product (CascadeType.ALL + orphanRemoval = true => ProductImage cũng bị xóa)
		productRepository.delete(product);
	}

	// =====================================================
	// DELETE ONE IMAGE
	// =====================================================
	@Override
	public Long deleteImage(Long imageId) {
		ProductImage image = imageRepository.findById(imageId)
				.orElseThrow(() -> new RuntimeException("Không tìm thấy hình ảnh"));

		Product product = image.getProduct();
		Long productId = product.getId();
		boolean wasPrimary = Boolean.TRUE.equals(image.getPrimary());

		// Xóa file vật lý
		deleteFile(image.getImageUrl());

		// Xóa khỏi collection
		product.getImages().remove(image);

		// Xóa DB
		imageRepository.delete(image);

		// Nếu xóa ảnh chính thì chọn ảnh đầu tiên còn lại
		if (wasPrimary && !product.getImages().isEmpty()) {
			ProductImage newPrimary = product.getImages().get(0);
			newPrimary.setPrimary(true);
			newPrimary.setDisplayOrder(0);
		}

		return productId;
	}

	// =====================================================
	// DELETE PHYSICAL FILE
	// =====================================================
	@Override
	public void deleteFile(String fileName) {
		if (fileName == null || fileName.isBlank()) {
			return;
		}

		try {
			Path uploadRoot = uploadDir.toAbsolutePath().normalize();
			Path file = uploadRoot.resolve(fileName).normalize();

			// Chống Path Traversal
			if (!file.startsWith(uploadRoot)) {
				throw new SecurityException("Tên file không hợp lệ");
			}

			Files.deleteIfExists(file);
		} catch (IOException e) {
			System.err.println("Không thể xóa file: " + fileName);
		}
	}

}
