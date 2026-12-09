-- Sample catalogue so the apps have something to show from day one.
-- NOTE: names, colours and graphics here are generic / Simpsons-inspired placeholders.
-- Official Simpsons characters and logos are licensed IP; add them only with a licence.

INSERT INTO categories (name, slug) VALUES
    (N'T-Shirts', N't-shirts'),
    (N'Hoodies',  N'hoodies'),
    (N'Caps',     N'caps');

INSERT INTO products (category_id, name, description, base_price, image_url, customizable, active)
SELECT c.id, v.name, v.description, v.base_price, v.image_url, 1, 1
FROM (VALUES
    (N't-shirts', N'Springfield Classic Tee',  N'Soft 100% cotton tee in cartoon-bright colours. Make it yours in the designer.', 249.00, N'/assets/products/classic-tee.png'),
    (N'hoodies',  N'Yellow Sky Hoodie',        N'Heavyweight fleece hoodie with a roomy front pocket.',                           549.00, N'/assets/products/sky-hoodie.png'),
    (N'caps',     N'Pink Frosting Cap',        N'Adjustable cotton cap, ready for a custom front print.',                          179.00, N'/assets/products/frosting-cap.png')
) AS v(category_slug, name, description, base_price, image_url)
JOIN categories c ON c.slug = v.category_slug;

-- Tee + hoodie: 4 colours x sizes
INSERT INTO product_variants (product_id, sku, size_label, color_name, color_hex, stock_qty, price_adjustment, active)
SELECT p.id,
       CONCAT(t.prefix, N'-', UPPER(LEFT(c.color_name, 3)), N'-', s.size_label),
       s.size_label, c.color_name, c.color_hex, 50,
       CASE WHEN s.size_label IN (N'XL', N'XXL') THEN 20.00 ELSE 0.00 END,
       1
FROM (VALUES (N'Springfield Classic Tee', N'TEE'), (N'Yellow Sky Hoodie', N'HOOD')) AS t(product_name, prefix)
JOIN products p ON p.name = t.product_name
CROSS JOIN (VALUES (N'S'), (N'M'), (N'L'), (N'XL'), (N'XXL')) AS s(size_label)
CROSS JOIN (VALUES
    (N'Sunshine Yellow', N'#FED90F'),
    (N'Sky Blue',        N'#1F75FE'),
    (N'Cream',           N'#FFF8DC'),
    (N'Tangerine',       N'#F9703E')
) AS c(color_name, color_hex);

-- Cap: one size
INSERT INTO product_variants (product_id, sku, size_label, color_name, color_hex, stock_qty, price_adjustment, active)
SELECT p.id, CONCAT(N'CAP-', UPPER(LEFT(c.color_name, 3)), N'-OS'), N'One Size', c.color_name, c.color_hex, 40, 0.00, 1
FROM products p
CROSS JOIN (VALUES
    (N'Pink Frosting', N'#F4A6C8'),
    (N'Sky Blue',      N'#1F75FE'),
    (N'Sunshine Yellow', N'#FED90F')
) AS c(color_name, color_hex)
WHERE p.name = N'Pink Frosting Cap';

-- Print areas (fractions of the mockup image)
INSERT INTO print_areas (product_id, name, x_pct, y_pct, width_pct, height_pct, extra_price)
SELECT p.id, a.name, a.x_pct, a.y_pct, a.width_pct, a.height_pct, a.extra_price
FROM products p
JOIN (VALUES
    (N'Springfield Classic Tee', N'FRONT',      0.25, 0.20, 0.50, 0.50,  0.00),
    (N'Springfield Classic Tee', N'BACK',       0.25, 0.18, 0.50, 0.55, 50.00),
    (N'Springfield Classic Tee', N'LEFT_CHEST', 0.55, 0.18, 0.18, 0.15, 25.00),
    (N'Yellow Sky Hoodie',       N'FRONT',      0.28, 0.25, 0.44, 0.35,  0.00),
    (N'Yellow Sky Hoodie',       N'BACK',       0.25, 0.18, 0.50, 0.55, 60.00),
    (N'Pink Frosting Cap',       N'FRONT',      0.30, 0.25, 0.40, 0.30,  0.00)
) AS a(product_name, name, x_pct, y_pct, width_pct, height_pct, extra_price)
    ON a.product_name = p.name;

-- Fonts (all open-licence Google Fonts with a cartoon feel)
INSERT INTO design_assets (name, type, url, price, active) VALUES
    (N'Fredoka',          N'FONT', NULL, 0.00, 1),
    (N'Bangers',          N'FONT', NULL, 0.00, 1),
    (N'Luckiest Guy',     N'FONT', NULL, 0.00, 1),
    (N'Permanent Marker', N'FONT', NULL, 0.00, 1);

-- Original generic graphics (placeholders: drop real PNG/SVG files at these paths)
INSERT INTO design_assets (name, type, url, price, active) VALUES
    (N'Frosted Donut',  N'GRAPHIC', N'/assets/graphics/frosted-donut.png',  15.00, 1),
    (N'Lightning Bolt', N'GRAPHIC', N'/assets/graphics/lightning-bolt.png', 10.00, 1),
    (N'Fluffy Cloud',   N'GRAPHIC', N'/assets/graphics/fluffy-cloud.png',   10.00, 1),
    (N'Cool Shades',    N'GRAPHIC', N'/assets/graphics/cool-shades.png',    15.00, 1),
    (N'Skateboard',     N'GRAPHIC', N'/assets/graphics/skateboard.png',     15.00, 1),
    (N'Comfy Couch',    N'GRAPHIC', N'/assets/graphics/comfy-couch.png',    20.00, 1);
