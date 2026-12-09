-- Simpsons Store: core schema (SQL Server / T-SQL)

CREATE TABLE users (
    id            BIGINT IDENTITY(1,1) NOT NULL PRIMARY KEY,
    email         NVARCHAR(255) NOT NULL,
    password_hash NVARCHAR(100) NOT NULL,
    full_name     NVARCHAR(150) NOT NULL,
    role          NVARCHAR(20)  NOT NULL,
    enabled       BIT           NOT NULL CONSTRAINT df_users_enabled DEFAULT 1,
    created_at    DATETIME2     NOT NULL CONSTRAINT df_users_created DEFAULT SYSUTCDATETIME(),
    CONSTRAINT uq_users_email UNIQUE (email),
    CONSTRAINT ck_users_role CHECK (role IN ('CUSTOMER', 'EMPLOYEE', 'ADMIN'))
);

CREATE TABLE categories (
    id   BIGINT IDENTITY(1,1) NOT NULL PRIMARY KEY,
    name NVARCHAR(100) NOT NULL,
    slug NVARCHAR(100) NOT NULL,
    CONSTRAINT uq_categories_slug UNIQUE (slug)
);

CREATE TABLE products (
    id          BIGINT IDENTITY(1,1) NOT NULL PRIMARY KEY,
    category_id BIGINT         NOT NULL,
    name        NVARCHAR(200)  NOT NULL,
    description NVARCHAR(2000) NULL,
    base_price  DECIMAL(10,2)  NOT NULL,
    image_url   NVARCHAR(500)  NULL,
    customizable BIT           NOT NULL CONSTRAINT df_products_custom DEFAULT 0,
    active      BIT            NOT NULL CONSTRAINT df_products_active DEFAULT 1,
    created_at  DATETIME2      NOT NULL CONSTRAINT df_products_created DEFAULT SYSUTCDATETIME(),
    CONSTRAINT fk_products_category FOREIGN KEY (category_id) REFERENCES categories (id),
    CONSTRAINT ck_products_price CHECK (base_price >= 0)
);
CREATE INDEX ix_products_category ON products (category_id);

CREATE TABLE product_variants (
    id               BIGINT IDENTITY(1,1) NOT NULL PRIMARY KEY,
    product_id       BIGINT        NOT NULL,
    sku              NVARCHAR(60)  NOT NULL,
    size_label       NVARCHAR(20)  NOT NULL,
    color_name       NVARCHAR(50)  NOT NULL,
    color_hex        NVARCHAR(7)   NOT NULL,
    stock_qty        INT           NOT NULL CONSTRAINT df_variants_stock DEFAULT 0,
    price_adjustment DECIMAL(10,2) NOT NULL CONSTRAINT df_variants_adj DEFAULT 0,
    active           BIT           NOT NULL CONSTRAINT df_variants_active DEFAULT 1,
    CONSTRAINT fk_variants_product FOREIGN KEY (product_id) REFERENCES products (id),
    CONSTRAINT uq_variants_sku UNIQUE (sku),
    CONSTRAINT ck_variants_stock CHECK (stock_qty >= 0)
);
CREATE INDEX ix_variants_product ON product_variants (product_id);

-- Where a design can be placed on a garment. Coordinates are fractions (0..1)
-- of the garment mockup image, so the same data works on any screen size.
CREATE TABLE print_areas (
    id           BIGINT IDENTITY(1,1) NOT NULL PRIMARY KEY,
    product_id   BIGINT        NOT NULL,
    name         NVARCHAR(50)  NOT NULL,
    x_pct        FLOAT         NOT NULL,
    y_pct        FLOAT         NOT NULL,
    width_pct    FLOAT         NOT NULL,
    height_pct   FLOAT         NOT NULL,
    extra_price  DECIMAL(10,2) NOT NULL CONSTRAINT df_print_areas_price DEFAULT 0,
    CONSTRAINT fk_print_areas_product FOREIGN KEY (product_id) REFERENCES products (id),
    CONSTRAINT ck_print_areas_box CHECK (
        x_pct >= 0 AND y_pct >= 0 AND width_pct > 0 AND height_pct > 0
        AND x_pct + width_pct <= 1 AND y_pct + height_pct <= 1)
);
CREATE INDEX ix_print_areas_product ON print_areas (product_id);

-- Graphics and fonts customers can use in the visual designer.
CREATE TABLE design_assets (
    id     BIGINT IDENTITY(1,1) NOT NULL PRIMARY KEY,
    name   NVARCHAR(100) NOT NULL,
    type   NVARCHAR(20)  NOT NULL,
    url    NVARCHAR(500) NULL,
    price  DECIMAL(10,2) NOT NULL CONSTRAINT df_assets_price DEFAULT 0,
    active BIT           NOT NULL CONSTRAINT df_assets_active DEFAULT 1,
    CONSTRAINT ck_assets_type CHECK (type IN ('GRAPHIC', 'FONT')),
    CONSTRAINT uq_assets_name_type UNIQUE (name, type)
);

CREATE TABLE custom_designs (
    id          BIGINT IDENTITY(1,1) NOT NULL PRIMARY KEY,
    user_id     BIGINT        NOT NULL,
    product_id  BIGINT        NOT NULL,
    variant_id  BIGINT        NOT NULL,
    name        NVARCHAR(100) NOT NULL,
    preview_url NVARCHAR(500) NULL,
    is_snapshot BIT           NOT NULL CONSTRAINT df_designs_snapshot DEFAULT 0, -- frozen copy attached to an order
    created_at  DATETIME2     NOT NULL CONSTRAINT df_designs_created DEFAULT SYSUTCDATETIME(),
    updated_at  DATETIME2     NOT NULL CONSTRAINT df_designs_updated DEFAULT SYSUTCDATETIME(),
    CONSTRAINT fk_designs_user FOREIGN KEY (user_id) REFERENCES users (id),
    CONSTRAINT fk_designs_product FOREIGN KEY (product_id) REFERENCES products (id),
    CONSTRAINT fk_designs_variant FOREIGN KEY (variant_id) REFERENCES product_variants (id)
);
CREATE INDEX ix_designs_user ON custom_designs (user_id, is_snapshot);

CREATE TABLE design_layers (
    id            BIGINT IDENTITY(1,1) NOT NULL PRIMARY KEY,
    design_id     BIGINT        NOT NULL,
    print_area_id BIGINT        NOT NULL,
    layer_type    NVARCHAR(20)  NOT NULL,
    asset_id      BIGINT        NULL,
    text_content  NVARCHAR(100) NULL,
    font_name     NVARCHAR(100) NULL,
    color_hex     NVARCHAR(7)   NULL,
    image_url     NVARCHAR(500) NULL,
    x             FLOAT         NOT NULL,  -- position/size as fractions (0..1) of the print area
    y             FLOAT         NOT NULL,
    width         FLOAT         NOT NULL,
    height        FLOAT         NOT NULL,
    rotation      FLOAT         NOT NULL CONSTRAINT df_layers_rot DEFAULT 0,
    z_index       INT           NOT NULL CONSTRAINT df_layers_z DEFAULT 0,
    CONSTRAINT fk_layers_design FOREIGN KEY (design_id) REFERENCES custom_designs (id) ON DELETE CASCADE,
    CONSTRAINT fk_layers_area FOREIGN KEY (print_area_id) REFERENCES print_areas (id),
    CONSTRAINT fk_layers_asset FOREIGN KEY (asset_id) REFERENCES design_assets (id),
    CONSTRAINT ck_layers_type CHECK (layer_type IN ('TEXT', 'IMAGE', 'GRAPHIC'))
);
CREATE INDEX ix_layers_design ON design_layers (design_id);

CREATE TABLE orders (
    id               BIGINT IDENTITY(1,1) NOT NULL PRIMARY KEY,
    user_id          BIGINT         NOT NULL,
    status           NVARCHAR(20)   NOT NULL,
    total            DECIMAL(12,2)  NOT NULL,
    shipping_name    NVARCHAR(150)  NOT NULL,
    shipping_address NVARCHAR(500)  NOT NULL,
    shipping_phone   NVARCHAR(30)   NOT NULL,
    created_at       DATETIME2      NOT NULL CONSTRAINT df_orders_created DEFAULT SYSUTCDATETIME(),
    CONSTRAINT fk_orders_user FOREIGN KEY (user_id) REFERENCES users (id),
    CONSTRAINT ck_orders_status CHECK (status IN
        ('PENDING', 'PAID', 'IN_PRODUCTION', 'SHIPPED', 'DELIVERED', 'CANCELLED'))
);
CREATE INDEX ix_orders_user ON orders (user_id, created_at DESC);
CREATE INDEX ix_orders_status ON orders (status, created_at DESC);

CREATE TABLE order_items (
    id         BIGINT IDENTITY(1,1) NOT NULL PRIMARY KEY,
    order_id   BIGINT        NOT NULL,
    variant_id BIGINT        NOT NULL,
    design_id  BIGINT        NULL,
    quantity   INT           NOT NULL,
    unit_price DECIMAL(10,2) NOT NULL,
    CONSTRAINT fk_items_order FOREIGN KEY (order_id) REFERENCES orders (id) ON DELETE CASCADE,
    CONSTRAINT fk_items_variant FOREIGN KEY (variant_id) REFERENCES product_variants (id),
    CONSTRAINT fk_items_design FOREIGN KEY (design_id) REFERENCES custom_designs (id),
    CONSTRAINT ck_items_qty CHECK (quantity BETWEEN 1 AND 100)
);
CREATE INDEX ix_items_order ON order_items (order_id);
