INSERT INTO categories(name) VALUES
  ('Fruits'), ('Vegetables'), ('Dairy'), ('Grains'), ('Bakery'), ('Beverages');

INSERT INTO products(category_id,name,price,stock) VALUES
  ((SELECT id FROM categories WHERE name='Fruits'),'Apple',50,24),
  ((SELECT id FROM categories WHERE name='Fruits'),'Banana',12,36),
  ((SELECT id FROM categories WHERE name='Fruits'),'Orange',30,18),
  ((SELECT id FROM categories WHERE name='Vegetables'),'Carrot',10,25),
  ((SELECT id FROM categories WHERE name='Vegetables'),'Potato',15,32),
  ((SELECT id FROM categories WHERE name='Vegetables'),'Tomato',20,16),
  ((SELECT id FROM categories WHERE name='Dairy'),'Milk',40,18),
  ((SELECT id FROM categories WHERE name='Dairy'),'Curd',35,12),
  ((SELECT id FROM categories WHERE name='Dairy'),'Paneer',95,4),
  ((SELECT id FROM categories WHERE name='Grains'),'Basmati Rice',120,20),
  ((SELECT id FROM categories WHERE name='Grains'),'Rolled Oats',85,15),
  ((SELECT id FROM categories WHERE name='Grains'),'Whole Wheat Flour',60,30),
  ((SELECT id FROM categories WHERE name='Bakery'),'Brown Bread',45,3),
  ((SELECT id FROM categories WHERE name='Bakery'),'Fruit Bun',25,18),
  ((SELECT id FROM categories WHERE name='Beverages'),'Green Tea',150,12),
  ((SELECT id FROM categories WHERE name='Beverages'),'Filter Coffee',180,10);
