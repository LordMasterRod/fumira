create table users (
  id bigserial primary key,
  email text not null unique,
  password_hash text not null,
  first_name text not null,
  last_name text not null,
  phone text,
  role text not null default 'CLIENT' check (role in ('CLIENT','GESTIONNAIRE','PHARMACIEN','ADMIN')),
  active boolean not null default true,
  created_at timestamptz not null default now()
);
create table sessions (
  token_hash text primary key,
  user_id bigint not null references users(id) on delete cascade,
  expires_at timestamptz not null
);
create table password_resets (
  token_hash text primary key,
  user_id bigint not null references users(id) on delete cascade,
  expires_at timestamptz not null
);
create table addresses (
  id bigserial primary key,
  user_id bigint not null references users(id) on delete cascade,
  label text not null,
  full_name text not null,
  phone text not null,
  address_line text not null,
  city text not null,
  country text not null
);
create index on addresses(user_id);

create table categories (
  id bigserial primary key,
  name text not null,
  slug text not null unique,
  description text not null default '',
  position int not null default 0,
  active boolean not null default true
);
create table products (
  id bigserial primary key,
  category_id bigint not null references categories(id),
  name text not null,
  slug text not null unique,
  sku text not null unique,
  short_description text not null default '',
  description text not null default '',
  composition text not null default '',
  usage_advice text not null default '',
  warnings text not null default '',
  format text not null default '',
  price_cents bigint not null check (price_cents >= 0),
  compare_at_cents bigint,
  stock int not null default 0 check (stock >= 0),
  low_stock_threshold int not null default 5,
  prescription_required boolean not null default false,
  active boolean not null default true,
  featured boolean not null default false,
  pack text not null default 'sachet',
  motif text not null default 'feuille',
  tint text not null default 'foret',
  created_at timestamptz not null default now(),
  updated_at timestamptz not null default now()
);
create index on products(category_id);
create table media (
  id uuid primary key default gen_random_uuid(),
  content_type text not null,
  data bytea not null,
  created_at timestamptz not null default now()
);
create table product_images (
  product_id bigint not null references products(id) on delete cascade,
  media_id uuid not null references media(id) on delete cascade,
  position int not null default 0,
  primary key (product_id, media_id)
);
create table favorites (
  user_id bigint not null references users(id) on delete cascade,
  product_id bigint not null references products(id) on delete cascade,
  primary key (user_id, product_id)
);
create table reviews (
  id bigserial primary key,
  product_id bigint not null references products(id) on delete cascade,
  user_id bigint not null references users(id) on delete cascade,
  rating int not null check (rating between 1 and 5),
  comment text not null default '',
  status text not null default 'EN_ATTENTE' check (status in ('EN_ATTENTE','PUBLIE','REFUSE')),
  created_at timestamptz not null default now(),
  unique (product_id, user_id)
);

create table delivery_zones (
  id bigserial primary key,
  name text not null,
  delay text not null default '',
  fee_cents bigint not null check (fee_cents >= 0),
  free_from_cents bigint,
  pickup boolean not null default false,
  position int not null default 0,
  active boolean not null default true
);
create table promo_codes (
  id bigserial primary key,
  code text not null unique,
  type text not null check (type in ('POURCENT','MONTANT')),
  value bigint not null check (value > 0),
  min_subtotal_cents bigint not null default 0,
  ends_at date,
  max_uses int,
  used_count int not null default 0,
  active boolean not null default true,
  check (type <> 'POURCENT' or value <= 100)
);
create sequence order_number_seq start 1001;
create table orders (
  id bigserial primary key,
  number text not null unique,
  token text not null unique,
  user_id bigint references users(id) on delete set null,
  email text not null,
  full_name text not null,
  phone text not null,
  address_line text not null default '',
  city text not null default '',
  country text not null default '',
  zone_name text not null,
  note text not null default '',
  subtotal_cents bigint not null,
  discount_cents bigint not null default 0,
  shipping_cents bigint not null default 0,
  total_cents bigint not null,
  refunded_cents bigint not null default 0,
  currency text not null,
  promo_code text,
  status text not null check (status in ('EN_ATTENTE_PAIEMENT','PAYEE','EN_PREPARATION','EXPEDIEE','LIVREE','ANNULEE','REMBOURSEE')),
  stock_reserved boolean not null default true,
  stripe_session_id text,
  stripe_payment_intent text,
  tracking text not null default '',
  created_at timestamptz not null default now(),
  paid_at timestamptz,
  expires_at timestamptz
);
create index on orders(user_id);
create index on orders(status);
create index on orders(created_at);
create index on orders(stripe_session_id);
create index on orders(stripe_payment_intent);
create table order_items (
  id bigserial primary key,
  order_id bigint not null references orders(id) on delete cascade,
  product_id bigint references products(id) on delete set null,
  name text not null,
  sku text not null,
  format text not null default '',
  unit_price_cents bigint not null,
  quantity int not null check (quantity > 0)
);
create index on order_items(order_id);
create index on order_items(product_id);
create table order_events (
  id bigserial primary key,
  order_id bigint not null references orders(id) on delete cascade,
  message text not null,
  internal boolean not null default false,
  actor text not null default 'Système',
  created_at timestamptz not null default now()
);
create index on order_events(order_id);
create table stripe_events (
  id text primary key,
  type text not null,
  received_at timestamptz not null default now()
);

create table prescriptions (
  id bigserial primary key,
  token text not null unique,
  user_id bigint references users(id) on delete set null,
  product_id bigint references products(id) on delete set null,
  product_name text not null,
  quantity int not null default 1,
  full_name text not null,
  email text not null,
  phone text not null,
  note text not null default '',
  file_name text not null,
  file_type text not null,
  file_data bytea,
  status text not null default 'RECUE' check (status in ('RECUE','VALIDEE','REFUSEE','REMISE')),
  pharmacist_note text not null default '',
  reviewed_by text,
  created_at timestamptz not null default now(),
  reviewed_at timestamptz
);
create table messages (
  id bigserial primary key,
  name text not null,
  email text not null,
  subject text not null,
  body text not null,
  handled boolean not null default false,
  created_at timestamptz not null default now()
);
create table settings (
  key text primary key,
  value text not null
);
create table audit_log (
  id bigserial primary key,
  actor text not null,
  action text not null,
  detail text not null default '',
  created_at timestamptz not null default now()
);

-- Recherche sans tenir compte des accents ni des majuscules
create function norm(t text) returns text language sql immutable as $$
  select translate(replace(lower(t), 'œ', 'oe'), 'àâäáãéèêëíìîïóòôöõúùûüçñ''’', 'aaaaaeeeeiiiiooooouuuucn  ')
$$;
