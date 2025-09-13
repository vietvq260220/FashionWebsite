package com.java6.datn.Controller;

import com.java6.datn.DTO.OrderDisplayDTO;
import com.java6.datn.DTO.OrderItemDTO;
import com.java6.datn.DTO.CartItemDTO;

import com.java6.datn.DTO.OrderDisplayDTO;
import com.java6.datn.DTO.ProductDTO;
import com.java6.datn.DTO.ReviewDTO;
import com.java6.datn.DTO.UserDTO;

import com.java6.datn.Entity.Order;
import com.java6.datn.Entity.OrderItem;
import com.java6.datn.Entity.ProductImage;
import com.java6.datn.Entity.User;
import com.java6.datn.Mapper.UserMapper;

import com.java6.datn.Repository.OrderRepository;
import com.java6.datn.Repository.ProductImageRepository;
import com.java6.datn.Repository.UserRepository;
import com.java6.datn.Service.EmailService;
import com.java6.datn.Service.ReviewService;
import com.java6.datn.Service.UserService;
import com.java6.datn.Service.VerificationTokenService;

import java.math.BigDecimal;
import java.security.Principal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

@Controller
@RequestMapping("/account")
public class AccountController {

	private final UserService userService;
	private final UserRepository userRepository;

	@Autowired
	private OrderRepository orderRepository;
	@Autowired
	private ProductImageRepository productImageRepository;
	@Autowired
	private PasswordEncoder passwordEncoder;
	@Autowired
	private VerificationTokenService tokenService;
	@Autowired
	private ReviewService reviewService;
	@Autowired
	private EmailService emailService;

	public AccountController(UserService userService, UserRepository userRepository) {
		this.userService = userService;
		this.userRepository = userRepository;

	}

	// Hiển thị form tài khoản
	@GetMapping
	public String showAccountPage(Model model) {
		Authentication authentication = SecurityContextHolder.getContext().getAuthentication();

		// ✅ Kiểm tra null hoặc anonymous user
		if (authentication == null || !authentication.isAuthenticated()
				|| authentication.getPrincipal().equals("anonymousUser")) {
			return "redirect:/login";
		}

		String email = authentication.getName();
		User userEntity = userRepository.findByEmail(email).orElseThrow(() -> new RuntimeException("User not found"));
		List<ReviewDTO> userReviews = new ArrayList<>();
		model.addAttribute("userVerified", userEntity.isEmailVerified());
		UserDTO userDTO = UserMapper.toDTO(userEntity);
		model.addAttribute("user", userDTO);

		long passwordAge = 0;
		if (userEntity.getPasswordChangedAt() != null) {
			passwordAge = ChronoUnit.DAYS.between(userEntity.getPasswordChangedAt().toLocalDate(), LocalDate.now());
		}
		model.addAttribute("passwordAge", passwordAge);

		List<Order> orders = orderRepository.findByUserUserID(userEntity.getUserID());

		List<OrderDisplayDTO> allOrders = new ArrayList<>();
		List<OrderDisplayDTO> deliveringOrders = new ArrayList<>();
		List<OrderDisplayDTO> completedOrders = new ArrayList<>();
		List<OrderDisplayDTO> canceledOrders = new ArrayList<>();
		List<OrderDisplayDTO> waitingOrders = new ArrayList<>();
		List<OrderDisplayDTO> processingOrders = new ArrayList<>();

		for (Order order : orders) {
		    List<OrderItemDTO> itemDTOs = new ArrayList<>();

		    for (OrderItem item : order.getOrderItems()) {
		        ProductImage img = productImageRepository.findFirstByProductAndIsMain(item.getProduct(), true);

		        OrderItemDTO itemDTO = OrderItemDTO.builder()
		                .productID(item.getProduct().getProductID())
		                .productSizeID(item.getProductSize() != null ? item.getProductSize().getProductSizeID() : null)
		                .productName(item.getProductName())
		                .size(item.getSize())
		                .quantity(item.getQuantity())
		                .price(item.getPrice())
		                .imageUrl(img != null ? img.getImageUrl() : "")
		                .totalPrice(item.getPrice().multiply(BigDecimal.valueOf(item.getQuantity())))
		                .build();

		        itemDTOs.add(itemDTO);
		    }
		 // Tính tổng tiền của đơn hàng
		    BigDecimal totalAmount = itemDTOs.stream()
		            .map(OrderItemDTO::getTotalPrice)   // lấy tổng tiền từng sản phẩm
		            .reduce(BigDecimal.ZERO, BigDecimal::add);
		    // ✅ Tính tổng giá trị của đơn
		    BigDecimal totalPrice = itemDTOs.stream()
		            .map(i -> i.getPrice().multiply(BigDecimal.valueOf(i.getQuantity())))
		            .reduce(BigDecimal.ZERO, BigDecimal::add);

		    // ✅ Map đơn hàng
		    OrderDisplayDTO dto = OrderDisplayDTO.builder()
		            .orderId(order.getOrderId())
		            .status(order.getStatus())
		            .shippingAddress(order.getShippingAddress())
		            .note(order.getNote())
		            .paymentMethodName(order.getPaymentMethodName())
		            .formattedDate(order.getOrderDate().toLocalDate().toString())
		            .orderItems(itemDTOs)
		            .badgeColor(
		                    switch (order.getStatus()) {
		                        case "Completed"  -> "bg-success";
		                        case "Delivering" -> "bg-primary";
		                        case "Canceled"   -> "bg-secondary";
		                        case "Pending"    -> "bg-warning";
		                        case "Processing" -> "bg-info";
		                        default           -> "bg-secondary";
		                    }
		            )
		            .totalPrice(totalPrice)
		            .totalAmount(totalAmount)
		            .build();

		    allOrders.add(dto);

		    switch (order.getStatus()) {
		        case "Delivering" -> deliveringOrders.add(dto);
		        case "Completed"  -> completedOrders.add(dto);
		        case "Canceled"   -> canceledOrders.add(dto);
		        case "Pending"    -> waitingOrders.add(dto);
		        case "Processing" -> processingOrders.add(dto);
		    }
		}

		model.addAttribute("allOrders", allOrders);
		model.addAttribute("deliveringOrders", deliveringOrders);
		model.addAttribute("completedOrders", completedOrders);
		model.addAttribute("canceledOrders", canceledOrders);
		model.addAttribute("waitingOrders", waitingOrders);
		model.addAttribute("processingOrders", processingOrders);
		model.addAttribute("userReviews", userReviews);
		return "account"; // account.html

	}

	// Xử lý cập nhật thông tin
	@PostMapping
	public String updateAccount(@ModelAttribute("user") UserDTO updatedUser, RedirectAttributes redirectAttributes) {
		Authentication authentication = SecurityContextHolder.getContext().getAuthentication();

		// ✅ Kiểm tra phòng thủ
		if (authentication == null || !authentication.isAuthenticated()
				|| authentication.getPrincipal().equals("anonymousUser")) {
			return "redirect:/login";
		}

		String email = authentication.getName();
		User userEntity = userRepository.findByEmail(email).orElseThrow(() -> new RuntimeException("User not found"));

		updatedUser.setUserId(userEntity.getUserID()); // giữ nguyên ID gốc
		userService.updateUser(updatedUser.getUserId(), updatedUser);

		redirectAttributes.addFlashAttribute("success", "Cập nhật thành công!");
		return "redirect:/account";
	}

	@PostMapping("/change-password")
	public String changePassword(@RequestParam("currentPassword") String currentPassword,
			@RequestParam("newPassword") String newPassword, @RequestParam("confirmPassword") String confirmPassword,
			RedirectAttributes redirectAttributes) {
		Authentication authentication = SecurityContextHolder.getContext().getAuthentication();

		if (authentication == null || !authentication.isAuthenticated()
				|| authentication.getPrincipal().equals("anonymousUser")) {
			return "redirect:/login";
		}

		String email = authentication.getName();
		User user = userRepository.findByEmail(email).orElseThrow(() -> new RuntimeException("User not found"));

		if (!userService.checkPassword(user, currentPassword)) {
			redirectAttributes.addFlashAttribute("error", "Mật khẩu hiện tại không đúng!");
			return "redirect:/account";
		}

		if (!newPassword.equals(confirmPassword)) {
			redirectAttributes.addFlashAttribute("error", "Mật khẩu mới không khớp!");
			return "redirect:/account";
		}

		user.setPassword(passwordEncoder.encode(newPassword));
		user.setPasswordChangedAt(LocalDateTime.now());
		userRepository.save(user);
		redirectAttributes.addFlashAttribute("success", "Đổi mật khẩu thành công!");
		return "redirect:/account";
	}

	@PostMapping("/review") // 👈 KHÔNG dùng "/account/review" vì đã có @RequestMapping("/account")
	public String submitReview(@ModelAttribute ReviewDTO reviewDTO, RedirectAttributes redirectAttributes) {

		try {
			reviewService.createReview(reviewDTO);
			redirectAttributes.addFlashAttribute("successMessage", "Đánh giá đã được gửi thành công!");
		} catch (Exception e) {
			e.printStackTrace();
			redirectAttributes.addFlashAttribute("errorMessage", "Đã xảy ra lỗi khi gửi đánh giá: " + e.getMessage());
		}

		return "redirect:/account";
	}

	@PostMapping("/send-otp")
	@ResponseBody
	public ResponseEntity<?> sendOtp() {
		Authentication authentication = SecurityContextHolder.getContext().getAuthentication();

		if (authentication == null || !authentication.isAuthenticated()
				|| authentication.getPrincipal().equals("anonymousUser")) {
			return ResponseEntity.status(HttpStatus.UNAUTHORIZED).body("Bạn chưa đăng nhập");
		}

		String email = authentication.getName();
		User user = userRepository.findByEmail(email).orElseThrow(() -> new RuntimeException("User not found"));

		try {
			String otp = tokenService.createOtpForUser(user);
			emailService.sendOtpEmail(email, otp);
			return ResponseEntity.ok("Mã OTP đã được gửi tới email của bạn");
		} catch (Exception e) {
			e.printStackTrace();
			return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body("Lỗi gửi OTP: " + e.getMessage());
		}

	}

	@PostMapping("/verify-otp")
	@ResponseBody
	public ResponseEntity<?> verifyOtp(@RequestParam("otp") String otp) {
		Authentication authentication = SecurityContextHolder.getContext().getAuthentication();

		if (authentication == null || !authentication.isAuthenticated()
				|| authentication.getPrincipal().equals("anonymousUser")) {
			return ResponseEntity.status(HttpStatus.UNAUTHORIZED).body("Bạn chưa đăng nhập");
		}

		String email = authentication.getName();
		User user = userRepository.findByEmail(email).orElseThrow(() -> new RuntimeException("User not found"));

		if (tokenService.verifyOtp(otp, user)) {
			user.setEmailVerified(true);
			userRepository.save(user);
			return ResponseEntity.ok("Xác minh email thành công!");
		} else {
			return ResponseEntity.badRequest().body("Mã OTP không hợp lệ hoặc đã hết hạn.");
		}
	}

	@PostMapping("/verify-email")
	@ResponseBody
	public ResponseEntity<?> verifyEmailAlias() {
		return sendOtp();
	}

}
