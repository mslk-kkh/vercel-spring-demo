insert into users (name, email)
values ('김하늘', 'haneul@example.com'),
       ('이준서', 'junseo@example.com'),
       ('박서연', 'seoyeon@example.com')
on conflict (email) do nothing;
