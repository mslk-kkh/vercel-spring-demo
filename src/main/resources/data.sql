-- Seeds demo rows only when the table is completely empty, so an existing users table keeps its
-- own data. Deliberately avoids ON CONFLICT, which would require a unique constraint on email
-- that the pre-existing table may not have.
insert into public.users (username, email)
select v.username, v.email
from (values ('김하늘', 'haneul@example.com'),
             ('이준서', 'junseo@example.com'),
             ('박서연', 'seoyeon@example.com')) as v(username, email)
where not exists (select 1 from public.users);
