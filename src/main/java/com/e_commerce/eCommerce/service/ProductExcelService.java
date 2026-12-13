package com.e_commerce.eCommerce.service;

import com.e_commerce.eCommerce.config.TenantContext;
import com.e_commerce.eCommerce.dto.RowError;
import com.e_commerce.eCommerce.dto.UploadResult;
import com.e_commerce.eCommerce.entity.*;
import com.e_commerce.eCommerce.enums.BrandStatus;
import com.e_commerce.eCommerce.enums.ReportType;
import com.e_commerce.eCommerce.event.ReportAuditEvenet;
import com.e_commerce.eCommerce.repository.BrandRepository;
import com.e_commerce.eCommerce.repository.CategoryRepository;
import com.e_commerce.eCommerce.repository.ProductRepository;
import com.e_commerce.eCommerce.repository.VendorRepository;
import jakarta.transaction.Transactional;
import lombok.Builder;
import lombok.Data;
import lombok.RequiredArgsConstructor;
import org.apache.poi.ss.usermodel.*;
import org.apache.poi.ss.util.CellRangeAddress;
import org.apache.poi.ss.util.CellRangeAddressList;
import org.apache.poi.xssf.usermodel.XSSFDataValidationHelper;
import org.apache.poi.xssf.usermodel.XSSFSheet;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.*;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class ProductExcelService {

    private final ProductRepository productRepository;
    private final CategoryRepository categoryRepository;
    private final BrandRepository brandRepository;
    private final VendorRepository vendorRepository;
    private final ApplicationEventPublisher eventPublisher;

    private final DataFormatter formatter = new DataFormatter();


    private static final String SHEET_PRODUCTS = "Products";
    private static final String SHEET_INSTRUCTIONS = "Instructions";
    private static final String SHEET_CATEGORY_LIST = "CategoryList";
    private static final String SHEET_BRAND_LIST = "BrandList";
    private static final int COMPANY_ROW = 0;
    private static final int TITLE_ROW = 1;
    private static final int INSTRUCTION_ROW = 2;
    private static final int HEADER_ROW = 3;
    private static final int DATA_START_ROW = 4;
    private static final int SAMPLE_ROW_COUNT = 3;
    private static final int BLANK_INPUT_ROWS = 200;

    // ---- Column layout (order matters: matches the template) ----
    private static final int COL_CATEGORY = 0;
    private static final int COL_NAME = 1;
    private static final int COL_DESCRIPTION = 2;
    private static final int COL_SELLING_PRICE = 3;
    private static final int COL_MRP = 4;
    private static final int COL_STOCK = 5;
    private static final int COL_UNIT = 6;
    private static final int COL_IMAGE = 7;
    private static final int COL_STATUS = 8;
    private static final int COL_FEATURED = 9;
    private static final int COL_BRAND = 10;

    private static final String[] HEADERS = {
            "Category ID", "Product Name", "Description", "Selling Price", "MRP",
            "Stock Quantity", "Unit", "Image URL", "Status", "Featured", "Brand ID"
    };

    private static final int COLUMN_COUNT = HEADERS.length;

    // Hidden marker column sits right after the last visible column
    private static final int SAMPLE_MARKER_COL = COLUMN_COUNT;
    private static final String SAMPLE_MARKER = "SAMPLE_ROW_DO_NOT_EDIT";

    private static final String[] VALID_UNITS = enumNames(ProductUnit.values());
    private static final String[] VALID_STATUSES = enumNames(ProductStatus.values());
    private static final String[] VALID_BOOLEANS = {"TRUE", "FALSE"};

    private static String[] enumNames(Enum<?>[] values) {
        return Arrays.stream(values).map(Enum::name).toArray(String[]::new);
    }

    private record SampleProduct(long categoryId, String name, String description, int sellingPrice, int mrp,
                                 int stock, String unit, String imageUrl, String status, boolean featured,
                                 long brandId) {
    }

    private static final List<SampleProduct> SAMPLES = List.of(
            new SampleProduct(1, "UltraTech Cement", "Premium OPC 53-grade cement, 50kg bag",
                    420, 450, 250, "BAG", "https://example.com/cement.jpg", "ACTIVE", true, 1),
            new SampleProduct(2, "Ambuja Cement", "PPC blended cement for general construction",
                    395, 410, 180, "BAG", "https://example.com/ambuja.jpg", "ACTIVE", true, 2),
            new SampleProduct(3, "Tata Steel TMT Bar", "Fe 500D grade, 12mm corrosion resistant",
                    62, 68, 500, "PIECE", "https://example.com/tmt.jpg", "ACTIVE", true, 3)
    );

    @Transactional
    public byte[] generateTemplate(User user) throws IOException {
        String tenantId = TenantContext.getTenantId();
        Vendor vendor = vendorRepository.findByTenantIdAndId(tenantId, user.getVendorId());

        List<ProductCategory> categories = categoryRepository.findByTenantIdAndVendorIdAndStatus(
                tenantId, vendor != null ? vendor.getId() : null, CategoryStatus.ACTIVE);
        List<Brands> brands = brandRepository.findAllByTenantIdAndBrandStatus(tenantId,BrandStatus.ACTIVE);

        try (XSSFWorkbook workbook = new XSSFWorkbook();
             ByteArrayOutputStream out = new ByteArrayOutputStream()) {

            Styles styles = new Styles(workbook);

            buildProductSheet(workbook, workbook.createSheet(SHEET_PRODUCTS), vendor, styles, categories, brands);
            buildInstructionsSheet(workbook.createSheet(SHEET_INSTRUCTIONS), styles, categories, brands);

            workbook.setActiveSheet(0);
            workbook.write(out);

            eventPublisher.publishEvent(
                    new ReportAuditEvenet(tenantId, user.getId(), ReportType.TEMPLATE, "excel","Bulk template Generated Successfully"));

            return out.toByteArray();
        }
    }

    private void buildProductSheet(XSSFWorkbook workbook, XSSFSheet sheet, Vendor vendor, Styles styles,
                                   List<ProductCategory> categories, List<Brands> brands) {

        sheet.setDefaultColumnWidth(22);
        sheet.setColumnWidth(COL_DESCRIPTION, 40 * 256);
        sheet.setColumnWidth(COL_IMAGE, 35 * 256);

        createMergedRow(sheet, COMPANY_ROW, 26,
                vendor != null ? vendor.getBussinessName() : "Your Store", styles.banner);
        createMergedRow(sheet, TITLE_ROW, 22, "Bulk Product Upload Template", styles.title);
        createMergedRow(sheet, INSTRUCTION_ROW, 18,
                "Fill data starting from row " + (DATA_START_ROW + 1)
                        + ". Do not change column order. Sample rows below are for reference only "
                        + "and are ignored automatically on upload, but you may delete them. "
                        + "See 'Instructions' sheet for field rules.",
                styles.instruction);
        Row headerRow = sheet.createRow(HEADER_ROW);
        headerRow.setHeightInPoints(20);
        for (int i = 0; i < HEADERS.length; i++) {
            Cell cell = headerRow.createCell(i);
            cell.setCellValue(HEADERS[i]);
            cell.setCellStyle(styles.header);
        }

        // ---- Sample rows + blank input rows ----
        writeSampleRows(sheet, styles);

        int firstBlankRow = DATA_START_ROW + SAMPLE_ROW_COUNT;
        int lastRow = firstBlankRow + BLANK_INPUT_ROWS - 1;
        for (int r = firstBlankRow; r <= lastRow; r++) {
            Row row = sheet.createRow(r);
            for (int c = 0; c < COLUMN_COUNT; c++) {
                row.createCell(c).setCellStyle(isCurrencyColumn(c) ? styles.currencyInput : styles.input);
            }
        }

        // ---- Dropdowns ----
        addExplicitDropdown(sheet, VALID_UNITS, COL_UNIT, lastRow);
        addExplicitDropdown(sheet, VALID_STATUSES, COL_STATUS, lastRow);
        addExplicitDropdown(sheet, VALID_BOOLEANS, COL_FEATURED, lastRow);

        addListDropdown(workbook, sheet, SHEET_CATEGORY_LIST,
                categories.stream().map(c -> c.getId() + " - " + c.getCategoryName()).toList(),
                COL_CATEGORY, lastRow, "Invalid Category", "Please choose a category from the dropdown list.");

        addListDropdown(workbook, sheet, SHEET_BRAND_LIST,
                brands.stream().map(b -> b.getId() + " - " + b.getBrandName()).toList(),
                COL_BRAND, lastRow, "Invalid Brand", "Please choose a brand from the dropdown list.");

        sheet.setColumnHidden(SAMPLE_MARKER_COL, true);
        sheet.createFreezePane(0, DATA_START_ROW);
    }

    private void writeSampleRows(XSSFSheet sheet, Styles styles) {
        for (int i = 0; i < SAMPLES.size(); i++) {
            SampleProduct s = SAMPLES.get(i);
            Row row = sheet.createRow(DATA_START_ROW + i);

            row.createCell(COL_CATEGORY).setCellValue(s.categoryId());
            row.createCell(COL_NAME).setCellValue(s.name());
            row.createCell(COL_DESCRIPTION).setCellValue(s.description());
            row.createCell(COL_SELLING_PRICE).setCellValue(s.sellingPrice());
            row.createCell(COL_MRP).setCellValue(s.mrp());
            row.createCell(COL_STOCK).setCellValue(s.stock());
            row.createCell(COL_UNIT).setCellValue(s.unit());
            row.createCell(COL_IMAGE).setCellValue(s.imageUrl());
            row.createCell(COL_STATUS).setCellValue(s.status());
            row.createCell(COL_FEATURED).setCellValue(s.featured());
            row.createCell(COL_BRAND).setCellValue(s.brandId());

            for (int c = 0; c < COLUMN_COUNT; c++) {
                row.getCell(c).setCellStyle(isCurrencyColumn(c) ? styles.currencySample : styles.sample);
            }
            row.createCell(SAMPLE_MARKER_COL).setCellValue(SAMPLE_MARKER);
        }
    }

    private void createMergedRow(XSSFSheet sheet, int rowIndex, float height, String text, CellStyle style) {
        Row row = sheet.createRow(rowIndex);
        row.setHeightInPoints(height);
        for (int i = 0; i < COLUMN_COUNT; i++) {
            Cell cell = row.createCell(i);
            cell.setCellStyle(style);
            if (i == 0) {
                cell.setCellValue(text);
            }
        }
        sheet.addMergedRegion(new CellRangeAddress(rowIndex, rowIndex, 0, COLUMN_COUNT - 1));
    }

    private boolean isCurrencyColumn(int column) {
        return column == COL_SELLING_PRICE || column == COL_MRP;
    }

    // ---- Dropdown helpers ----

    private void addExplicitDropdown(XSSFSheet sheet, String[] options, int column, int lastRow) {
        XSSFDataValidationHelper helper = new XSSFDataValidationHelper(sheet);
        DataValidationConstraint constraint = helper.createExplicitListConstraint(options);
        applyValidation(sheet, helper, constraint, column, lastRow,
                "Invalid Value", "Please choose a value from the dropdown list.");
    }

    /**
     * Writes items into a hidden sheet and points a dropdown at them.
     * Skipped silently when there are no items.
     */
    private void addListDropdown(XSSFWorkbook workbook, XSSFSheet sheet, String listSheetName,
                                 List<String> items, int column, int lastRow,
                                 String errorTitle, String errorMessage) {
        if (items.isEmpty()) {
            return;
        }

        XSSFSheet listSheet = workbook.createSheet(listSheetName);
        for (int i = 0; i < items.size(); i++) {
            listSheet.createRow(i).createCell(0).setCellValue(items.get(i));
        }
        workbook.setSheetHidden(workbook.getSheetIndex(listSheet), true);

        XSSFDataValidationHelper helper = new XSSFDataValidationHelper(sheet);
        DataValidationConstraint constraint =
                helper.createFormulaListConstraint(listSheetName + "!$A$1:$A$" + items.size());
        applyValidation(sheet, helper, constraint, column, lastRow, errorTitle, errorMessage);
    }

    private void applyValidation(XSSFSheet sheet, XSSFDataValidationHelper helper,
                                 DataValidationConstraint constraint, int column, int lastRow,
                                 String errorTitle, String errorMessage) {
        CellRangeAddressList range = new CellRangeAddressList(DATA_START_ROW, lastRow, column, column);
        DataValidation validation = helper.createValidation(constraint, range);
        validation.setSuppressDropDownArrow(true);
        validation.setShowErrorBox(true);
        validation.createErrorBox(errorTitle, errorMessage);
        sheet.addValidationData(validation);
    }

    // ---- Instructions sheet ----

    private void buildInstructionsSheet(XSSFSheet sheet, Styles styles,
                                        List<ProductCategory> categories, List<Brands> brands) {
        sheet.setColumnWidth(0, 22 * 256);
        sheet.setColumnWidth(1, 60 * 256);

        Row header = sheet.createRow(0);
        writeCell(header, 0, "Column", styles.header);
        writeCell(header, 1, "Rules", styles.header);

        String availableCategories = categories.stream()
                .map(c -> c.getId() + " - " + c.getCategoryName())
                .collect(Collectors.joining(", "));
        String availableBrands = brands.stream()
                .map(b -> b.getId() + " - " + b.getBrandName())
                .collect(Collectors.joining(", "));

        String[][] rules = {
                {"Category ID", "Required. Choose from the dropdown - shows \"ID - Category Name\", only your active categories are listed."},
                {"Product Name", "Required. Max 150 characters."},
                {"Description", "Optional. Plain text, no formulas."},
                {"Selling Price", "Required. Numeric, must be greater than 0."},
                {"MRP", "Required. Numeric, must be greater than or equal to Selling Price."},
                {"Stock Quantity", "Required. Whole number, 0 or more."},
                {"Unit", "Required. Choose from the dropdown (" + String.join(", ", VALID_UNITS) + ")."},
                {"Image URL", "Optional. Must be a direct, publicly accessible image link."},
                {"Status", "Required. Choose ACTIVE or INACTIVE from the dropdown."},
                {"Featured", "Required. Choose TRUE or FALSE from the dropdown."},
                {"Brand ID", "Optional. Choose from the dropdown - shows \"ID - Brand Name\", only your active brands are listed."},
                {"Sample rows", "The first 3 filled-in rows below the header are examples only. "
                        + "They are ignored automatically when you upload, even if you don't delete them."},
                {"Available Categories", availableCategories.isEmpty() ? "No active categories found." : availableCategories},
                {"Available Brands", availableBrands.isEmpty() ? "No active brands found." : availableBrands}
        };

        for (int i = 0; i < rules.length; i++) {
            Row row = sheet.createRow(i + 1);
            writeCell(row, 0, rules[i][0], styles.sample);
            writeCell(row, 1, rules[i][1], styles.sample);
        }
    }

    private void writeCell(Row row, int column, String value, CellStyle style) {
        Cell cell = row.createCell(column);
        cell.setCellValue(value);
        cell.setCellStyle(style);
    }

//Added To Bulk Upload Excel
    @Transactional
    public UploadResult uploadProducts(MultipartFile file, User user) throws IOException {
        String tenantId = TenantContext.getTenantId();
        LookupCache lookups = new LookupCache(tenantId, user.getVendorId());

        List<ParsedProductRow> validRows = new ArrayList<>();
        List<RowError> errors = new ArrayList<>();
        Set<String> seenInFile = new HashSet<>();
        try (Workbook workbook = new XSSFWorkbook(file.getInputStream())) {
            Sheet sheet = workbook.getSheetAt(0);
            for (int i = DATA_START_ROW; i <= sheet.getLastRowNum(); i++) {
                Row row = sheet.getRow(i);
                if (row == null || isRowEmpty(row) || isSampleRow(row)) {
                    continue;
                }
                List<String> rowErrors = new ArrayList<>();
                ParsedProductRow parsed = parseRow(row, user, lookups, seenInFile, rowErrors);

                if (rowErrors.isEmpty()) {
                    validRows.add(parsed);
                } else {
                    errors.add(new RowError(i + 1, rowErrors));
                }
            }
        }

        LocalDateTime now = LocalDateTime.now();
        List<Product> products = validRows.stream()
                .map(r -> toProduct(r, tenantId, user, now))
                .toList();
        productRepository.saveAll(products);
        eventPublisher.publishEvent(
                new ReportAuditEvenet(tenantId, user.getId(), ReportType.TEMPLATE, "excel","Bulk template Uploaded Successfully"));

        return UploadResult.builder()
                .totalRowsProcessed(validRows.size() + errors.size())
                .successCount(validRows.size())
                .failureCount(errors.size())
                .rowErrors(errors)
                .build();
    }


    private ParsedProductRow parseRow(Row row, User user, LookupCache lookups,
                                      Set<String> seenInFile, List<String> rowErrors) {


        Long categoryId = parseLeadingId(getCellValue(row, COL_CATEGORY), "Category ID", true, rowErrors);
        if (categoryId != null && !lookups.categoryExists(categoryId)) {
            rowErrors.add("Category does not exist. Please use a category from the dropdown.");
        }
        Long brandId = parseLeadingId(getCellValue(row, COL_BRAND), "Brand ID", false, rowErrors);
        if (brandId != null && !lookups.brandExists(brandId)) {
            rowErrors.add("Brand does not exist. Please use a brand from the dropdown.");
        }

        String productName = requireText(getCellValue(row, COL_NAME), "Product Name", rowErrors);
        if (productName != null && productName.length() > 150) {
            rowErrors.add("Product Name cannot exceed 150 characters.");
        }
        if (productName != null && categoryId != null) {
            if (productRepository.existsByVendorIdAndCategoryIdAndProductNameIgnoreCase(
                    user.getVendorId(), categoryId, productName)) {
                rowErrors.add("Product already exists. Skipped.");
            } else if (!seenInFile.add(categoryId + ":" + productName.toLowerCase())) {
                rowErrors.add("Duplicate of an earlier row in this file.");
            }
        }
        String description = getCellValue(row, COL_DESCRIPTION);
        String imageUrl = getCellValue(row, COL_IMAGE);
        BigDecimal sellingPrice = parseDecimal(getCellValue(row, COL_SELLING_PRICE), "Selling Price", rowErrors);
        BigDecimal mrp = parseDecimal(getCellValue(row, COL_MRP), "MRP", rowErrors);
        Integer stock = parseInt(getCellValue(row, COL_STOCK), "Stock Quantity", rowErrors);

        if (sellingPrice != null && sellingPrice.signum() <= 0) {
            rowErrors.add("Selling Price must be greater than 0.");
        }
        if (sellingPrice != null && mrp != null && mrp.compareTo(sellingPrice) < 0) {
            rowErrors.add("MRP cannot be less than Selling Price.");
        }
        if (stock != null && stock < 0) {
            rowErrors.add("Stock Quantity cannot be negative.");
        }

        String unit = requireText(getCellValue(row, COL_UNIT), "Unit", rowErrors);
        if (unit != null && !isOneOf(unit, VALID_UNITS)) {
            rowErrors.add("Unit '" + unit + "' is not one of the allowed values.");
        }

        ProductStatus status = null;
        String statusText = requireText(getCellValue(row, COL_STATUS), "Status", rowErrors);
        if (statusText != null) {
            if (isOneOf(statusText, VALID_STATUSES)) {
                status = ProductStatus.valueOf(statusText.toUpperCase());
            } else {
                rowErrors.add("Status '" + statusText + "' must be ACTIVE or INACTIVE.");
            }
        }

        Boolean featured = null;
        String featuredText = requireText(getCellValue(row, COL_FEATURED), "Featured", rowErrors);
        if (featuredText != null) {
            if (isOneOf(featuredText, VALID_BOOLEANS)) {
                featured = Boolean.parseBoolean(featuredText);
            } else {
                rowErrors.add("Featured '" + featuredText + "' must be TRUE or FALSE.");
            }
        }

        return ParsedProductRow.builder()
                .categoryId(categoryId)
                .brandId(brandId)
                .productName(productName)
                .description(description)
                .sellingPrice(sellingPrice)
                .mrp(mrp)
                .stockQuantity(stock)
                .unit(unit)
                .imageUrl(imageUrl)
                .status(status)
                .featured(featured)
                .build();
    }

    private Product toProduct(ParsedProductRow r, String tenantId, User user, LocalDateTime now) {
        return Product.builder()
                .tenantId(tenantId)
                .vendorId(user.getVendorId())
                .categoryId(r.getCategoryId())
                .brandId(r.getBrandId())
                .productName(r.getProductName())
                .description(r.getDescription())
                .sellingPrice(r.getSellingPrice())
                .mrp(r.getMrp())
                .stockQuantity(r.getStockQuantity())
                .unit(ProductUnit.valueOf(r.getUnit().toUpperCase()))
                .productImage(r.getImageUrl())
                .status(r.getStatus())
                .featured(r.getFeatured())
                .createdBy(user.getId())
                .updatedBy(user.getId())
                .createdAt(now)
                .updatedAt(now)
                .build();
    }

    private class LookupCache {
        private final String tenantId;
        private final Long vendorId;
        private final Map<Long, Boolean> categories = new HashMap<>();
        private final Map<Long, Boolean> brands = new HashMap<>();

        LookupCache(String tenantId, Long vendorId) {
            this.tenantId = tenantId;
            this.vendorId = vendorId;
        }

        boolean categoryExists(Long id) {
            return categories.computeIfAbsent(id, key ->
                    categoryRepository.findByIdAndVendorIdAndTenantId(key, vendorId, tenantId) != null);
        }

        boolean brandExists(Long id) {
            return brands.computeIfAbsent(id, key ->
                    brandRepository.existsByIdAndTenantId(key, tenantId));
        }
    }

    // =========================================================================
    // Parsing helpers
    // =========================================================================

    private String getCellValue(Row row, int cellIndex) {
        Cell cell = row.getCell(cellIndex);
        return cell == null ? "" : formatter.formatCellValue(cell).trim();
    }

    private boolean isRowEmpty(Row row) {
        for (int i = 0; i < COLUMN_COUNT; i++) {
            if (!getCellValue(row, i).isBlank()) {
                return false;
            }
        }
        return true;
    }

    private boolean isSampleRow(Row row) {
        return SAMPLE_MARKER.equals(getCellValue(row, SAMPLE_MARKER_COL));
    }

    private boolean isOneOf(String value, String[] allowed) {
        return Arrays.stream(allowed).anyMatch(a -> a.equalsIgnoreCase(value));
    }

    /**
     * Reads the numeric id from a dropdown value like "12 - Cement" (or a plain "12").
     */
    private Long parseLeadingId(String value, String field, boolean required, List<String> errors) {
        if (value == null || value.isBlank()) {
            if (required) {
                errors.add(field + " is required.");
            }
            return null;
        }
        String leadingDigits = value.trim().split("\\s*-\\s*", 2)[0].trim();
        try {
            return Long.parseLong(leadingDigits);
        } catch (NumberFormatException e) {
            errors.add(field + " must be selected from the dropdown.");
            return null;
        }
    }

    private String requireText(String value, String field, List<String> errors) {
        if (value == null || value.isBlank()) {
            errors.add(field + " is required.");
            return null;
        }
        return value;
    }

    private Integer parseInt(String value, String field, List<String> errors) {
        if (value == null || value.isBlank()) {
            errors.add(field + " is required.");
            return null;
        }
        try {
            return Integer.parseInt(value.replace(",", ""));
        } catch (NumberFormatException e) {
            errors.add(field + " must be a whole number.");
            return null;
        }
    }

    private BigDecimal parseDecimal(String value, String field, List<String> errors) {
        if (value == null || value.isBlank()) {
            errors.add(field + " is required.");
            return null;
        }
        try {
            // DataFormatter returns "1,234.00" for currency-formatted cells, so strip separators
            return new BigDecimal(value.replace(",", ""));
        } catch (NumberFormatException e) {
            errors.add(field + " must be a valid number.");
            return null;
        }
    }

    // =========================================================================
    // Styles
    // =========================================================================

    private static class Styles {

        final CellStyle banner;
        final CellStyle title;
        final CellStyle instruction;
        final CellStyle header;
        final CellStyle sample;
        final CellStyle currencySample;
        final CellStyle input;
        final CellStyle currencyInput;

        Styles(Workbook wb) {
            banner = filled(wb, IndexedColors.BLACK, font(wb, true, false, 14, IndexedColors.WHITE), false);
            title = filled(wb, IndexedColors.DARK_BLUE, font(wb, true, false, 16, IndexedColors.WHITE), false);
            header = filled(wb, IndexedColors.DARK_BLUE, font(wb, true, false, 11, IndexedColors.WHITE), true);

            instruction = filled(wb, IndexedColors.LIGHT_YELLOW, font(wb, false, true, 10, IndexedColors.DARK_RED), false);
            instruction.setAlignment(HorizontalAlignment.LEFT);

            sample = cell(wb, IndexedColors.LIGHT_CORNFLOWER_BLUE);
            currencySample = currency(wb, IndexedColors.LIGHT_CORNFLOWER_BLUE);
            input = cell(wb, IndexedColors.WHITE);
            currencyInput = currency(wb, IndexedColors.WHITE);
        }

        private static Font font(Workbook wb, boolean bold, boolean italic, int size, IndexedColors color) {
            Font font = wb.createFont();
            font.setBold(bold);
            font.setItalic(italic);
            font.setFontHeightInPoints((short) size);
            font.setColor(color.getIndex());
            return font;
        }

        /** Centered, solid-filled style used for banner/title/header rows. */
        private static CellStyle filled(Workbook wb, IndexedColors fill, Font font, boolean bordered) {
            CellStyle style = wb.createCellStyle();
            style.setFont(font);
            style.setFillForegroundColor(fill.getIndex());
            style.setFillPattern(FillPatternType.SOLID_FOREGROUND);
            style.setAlignment(HorizontalAlignment.CENTER);
            style.setVerticalAlignment(VerticalAlignment.CENTER);
            if (bordered) {
                applyThinBorder(style);
            }
            return style;
        }

        /** Bordered data cell with the given background. */
        private static CellStyle cell(Workbook wb, IndexedColors fill) {
            CellStyle style = wb.createCellStyle();
            style.setFillForegroundColor(fill.getIndex());
            style.setFillPattern(FillPatternType.SOLID_FOREGROUND);
            style.setVerticalAlignment(VerticalAlignment.CENTER);
            applyThinBorder(style);
            return style;
        }

        private static CellStyle currency(Workbook wb, IndexedColors fill) {
            CellStyle style = cell(wb, fill);
            style.setDataFormat(wb.createDataFormat().getFormat("#,##0.00"));
            return style;
        }

        private static void applyThinBorder(CellStyle style) {
            style.setBorderBottom(BorderStyle.THIN);
            style.setBorderTop(BorderStyle.THIN);
            style.setBorderLeft(BorderStyle.THIN);
            style.setBorderRight(BorderStyle.THIN);
        }
    }

    // =========================================================================
    // DTO
    // =========================================================================

    @Data
    @Builder
    public static class ParsedProductRow {
        private Long categoryId;
        private Long brandId;
        private String productName;
        private String description;
        private BigDecimal sellingPrice;
        private BigDecimal mrp;
        private Integer stockQuantity;
        private String unit;
        private String imageUrl;
        private ProductStatus status;
        private Boolean featured;
    }
}