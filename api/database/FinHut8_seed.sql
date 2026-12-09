-- Dados de demonstração. Execute após Hut8_completo.sql em uma base de teste.
-- Reaproveita os quatro projetos e o único caixa existentes.
-- As quatro contas ADMIN terão a senha 1234. Não use em produção.
BEGIN;
DO $carga$
DECLARE
    empresa integer;
    caixa_geral integer;
    item record;
    projeto_atual integer;
    contrato_atual integer;
    parcela_atual integer;
    valor_parcela numeric(9,2);
    vencimento date;
BEGIN
    LOCK TABLE public.caixa, public.projeto, public.contrato, public.meta_financeira,
        public.transacao, public.usuario IN SHARE ROW EXCLUSIVE MODE;

    SELECT id INTO STRICT empresa FROM public.empresa_junior WHERE nome = 'Hut8';
    IF (SELECT count(*) FROM public.caixa) <> 1 THEN
        RAISE EXCEPTION 'É necessário exatamente um caixa. Confira a instalação de Hut8_completo.sql.';
    END IF;
    SELECT id INTO STRICT caixa_geral FROM public.caixa WHERE empresa_junior_id = empresa;

    IF EXISTS (SELECT FROM public.contrato) OR EXISTS (SELECT FROM public.meta_financeira)
       OR EXISTS (SELECT FROM public.transacao) THEN
        RAISE NOTICE 'Já existem contratos, metas ou transações. Nenhum dado foi alterado.';
        RETURN;
    END IF;
    IF (SELECT count(*) FROM public.projeto) <> 4 OR EXISTS (
        SELECT FROM public.usuario WHERE email NOT IN
        ('gabriel@email.com','gustavo@email.com','celina@email.com','yan@email.com')
    ) THEN
        RAISE EXCEPTION 'A carga requer os dados iniciais de Hut8_completo.sql.';
    END IF;

    -- Mantém os IDs e matrículas dos usuários existentes.
    INSERT INTO public.usuario (nome, email, senha_hash, role, curso, matricula, semestre_ingresso)
    SELECT u.nome, u.nome || '@email.com', crypt('1234', gen_salt('bf', 10)),
           'ADMIN', 'CCOMP', u.matricula, '20261'
    FROM (VALUES ('gabriel','20260001'), ('gustavo','20260002'),
                 ('celina','20260003'), ('yan','20260004')) AS u(nome, matricula)
    ON CONFLICT (email) DO UPDATE
        SET senha_hash = EXCLUDED.senha_hash, nome = EXCLUDED.nome;

    INSERT INTO public.meta_financeira (empresa_junior_id, nome, data_inicio, data_fim, valor_meta)
    VALUES (empresa, 'Reserva financeira', CURRENT_DATE - 90, CURRENT_DATE + 180, 10000.00);

    -- Uma receita por parcela paga. As próximas parcelas ficam pendentes.
    FOR item IN SELECT * FROM (VALUES
        ('Projeto Alfa',  'Aurora Tecnologia',  4, 2, '20260001'),
        ('Projeto Beta',  'Café do Porto',      2, 1, '20260002'),
        ('Projeto Gama',  'Conecta Educação',   3, 1, '20260003'),
        ('Projeto Delta', 'Estúdio Horizonte',  5, 2, '20260004')
    ) AS dados(projeto, cliente, quantidade, pagas, responsavel)
    LOOP
        SELECT id INTO STRICT projeto_atual FROM public.projeto
        WHERE empresa_junior_id = empresa AND nome = item.projeto;

        valor_parcela := 500 + 50 * floor(random() * 15);
        INSERT INTO public.contrato (projeto_id, cliente_nome, valor_total, data_inicio, data_fim, status)
        VALUES (projeto_atual, item.cliente, valor_parcela * item.quantidade,
                CURRENT_DATE - 30 * item.pagas - 10,
                CURRENT_DATE + 30 * (item.quantidade - item.pagas), 'ATIVO')
        RETURNING id INTO contrato_atual;

        FOR n IN 1..item.quantidade LOOP
            vencimento := CURRENT_DATE + 30 * (n - item.pagas) - (1 + floor(random() * 9)::integer);
            INSERT INTO public.prestacao (contrato_id, numero, valor, data_vencimento, status)
            VALUES (contrato_atual, n, valor_parcela, vencimento,
                    CASE WHEN n <= item.pagas THEN 'PAGA' ELSE 'PENDENTE' END)
            RETURNING id INTO parcela_atual;

            IF n <= item.pagas THEN
                INSERT INTO public.transacao (caixa_id, registrado_por_id, projeto_id, prestacao_id,
                    descricao, tipo, categoria_transacao, valor, data_movimento)
                VALUES (caixa_geral, item.responsavel, projeto_atual, parcela_atual,
                        item.projeto || ' - Parcela ' || n, 'RECEITA', 'VENDA', valor_parcela, vencimento);
            END IF;
        END LOOP;
    END LOOP;

    INSERT INTO public.transacao (caixa_id, registrado_por_id, categoria_id, descricao,
                                   tipo, categoria_transacao, valor, data_movimento)
    SELECT caixa_geral, d.autor, c.id, d.descricao, 'DESPESA', d.natureza,
           round((20 + random() * 55)::numeric, 2), CURRENT_DATE - floor(random() * 28)::integer
    FROM (VALUES
        ('20260001','Servidores','Hospedagem mensal','OUTROS'),
        ('20260002','Escritório','Mouse USB','EQUIPAMENTO'),
        ('20260003','Eventos','Lanche da equipe','ALIMENTOS'),
        ('20260004','Eventos','Material para oficina','EVENTOS'),
        ('20260001','Escritório','Papel e canetas','OUTROS'),
        ('20260003','Servidores','Renovação de domínio','OUTROS')
    ) AS d(autor, verba, descricao, natureza)
    JOIN public.categoria_orcamentaria c ON c.empresa_junior_id = empresa AND c.nome = d.verba;
    IF (SELECT count(*) FROM public.transacao) <> 12 THEN
        RAISE EXCEPTION 'Confira as verbas Eventos, Escritório e Servidores. Carga cancelada.';
    END IF;
END;
$carga$;
COMMIT;
