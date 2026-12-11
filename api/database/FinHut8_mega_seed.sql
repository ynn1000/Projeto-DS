BEGIN;

CREATE EXTENSION IF NOT EXISTS pgcrypto;

INSERT INTO public.empresa_junior (nome)
VALUES ('Hut8')
ON CONFLICT (nome) DO NOTHING;

INSERT INTO public.squad (empresa_junior_id, nome)
SELECT e.id, s.nome
FROM public.empresa_junior e
CROSS JOIN (VALUES ('SEED-TEC'), ('SEED-DES'), ('SEED-NEG')) AS s(nome)
WHERE e.nome = 'Hut8'
ON CONFLICT (empresa_junior_id, nome) DO NOTHING;

INSERT INTO public.caixa (empresa_junior_id, nome, saldo_inicial, limite_despesas)
SELECT e.id, 'Caixa Geral', 25000.00, 4500.00
FROM public.empresa_junior e
WHERE e.nome = 'Hut8'
  AND NOT EXISTS (
      SELECT 1 FROM public.caixa c
      WHERE c.empresa_junior_id = e.id AND c.nome = 'Caixa Geral'
  );

INSERT INTO public.categoria_orcamentaria (empresa_junior_id, nome, descricao, ativa)
SELECT e.id, c.nome, c.descricao, TRUE
FROM public.empresa_junior e
CROSS JOIN (VALUES
    ('Eventos', 'Eventos e integracao da equipe'),
    ('Escritório', 'Materiais e estrutura do escritorio'),
    ('Servidores', 'Infraestrutura e servicos digitais'),
    ('Marketing', 'Divulgacao e comunicacao'),
    ('Capacitação', 'Cursos e desenvolvimento da equipe')
) AS c(nome, descricao)
WHERE e.nome = 'Hut8'
ON CONFLICT (empresa_junior_id, nome) DO NOTHING;

INSERT INTO public.usuario (
    matricula, senha_hash, ativo, role, nome, email, curso,
    semestre_ingresso, squad_id, papel_squad
)
SELECT u.matricula,
       crypt('Hut8Demo#2026', gen_salt('bf', 10)),
       TRUE, u.role, u.nome, u.email, u.curso, u.semestre_ingresso,
       s.id, u.papel_squad
FROM public.empresa_junior e
CROSS JOIN (VALUES
    ('28910001', 'ADMIN', 'Ada Seed',       'admin.seed@hut8.test',       'CCOMP',   '20241', 'DIRETOR', 'SEED-TEC'),
    ('28910002', 'ADMIN', 'Linus Seed',     'admin.financeiro@hut8.test', 'ENGCOMP', '20232', 'DIRETOR', 'SEED-NEG'),
    ('28910003', 'USER',  'Grace Seed',     'membro.tec@hut8.test',       'CCOMP',   '20251', 'MEMBRO',  'SEED-TEC'),
    ('28910004', 'USER',  'Margaret Seed',  'membro.design@hut8.test',    'DESIGN',  '20242', 'MEMBRO',  'SEED-DES'),
    ('28910005', 'USER',  'Alan Seed',      'membro.negocios@hut8.test',  'ENGCOMP', '20231', 'MEMBRO',  'SEED-NEG'),
    ('28910006', 'USER',  'Katherine Seed', 'membro.outro@hut8.test',     'OUTRO',   '20252', 'MEMBRO',  'SEED-TEC')
) AS u(matricula, role, nome, email, curso, semestre_ingresso, papel_squad, squad)
JOIN public.squad s
  ON s.empresa_junior_id = e.id AND s.nome = u.squad
WHERE e.nome = 'Hut8'
ON CONFLICT (email) DO UPDATE SET
    senha_hash = EXCLUDED.senha_hash,
    ativo = TRUE,
    role = EXCLUDED.role,
    nome = EXCLUDED.nome,
    matricula = EXCLUDED.matricula,
    curso = EXCLUDED.curso,
    semestre_ingresso = EXCLUDED.semestre_ingresso,
    squad_id = EXCLUDED.squad_id,
    papel_squad = EXCLUDED.papel_squad;

INSERT INTO public.meta_financeira (empresa_junior_id, nome, data_inicio, data_fim, valor_meta)
SELECT e.id, m.nome, m.data_inicio, m.data_fim, m.valor_meta
FROM public.empresa_junior e
CROSS JOIN (VALUES
    ('SEED | Reserva anual', CURRENT_DATE - 60, CURRENT_DATE + 305, 30000.00::numeric),
    ('SEED | Equipamentos', CURRENT_DATE - 15, CURRENT_DATE + 165, 8500.00::numeric),
    ('SEED | Formacao', CURRENT_DATE, CURRENT_DATE + 240, 6000.00::numeric)
) AS m(nome, data_inicio, data_fim, valor_meta)
WHERE e.nome = 'Hut8'
  AND NOT EXISTS (
      SELECT 1 FROM public.meta_financeira existente
      WHERE existente.empresa_junior_id = e.id AND existente.nome = m.nome
  );

INSERT INTO public.orcamento_periodo (
    empresa_junior_id, nome, data_inicio, data_fim, valor_total, status
)
SELECT e.id, p.nome, p.data_inicio, p.data_fim, p.valor_total, p.status
FROM public.empresa_junior e
CROSS JOIN (VALUES
    ('SEED | Ciclo atual', CURRENT_DATE - 45, CURRENT_DATE + 135, 12000.00::numeric, 'ATIVO'),
    ('SEED | Ciclo anterior', CURRENT_DATE - 400, CURRENT_DATE - 220, 9500.00::numeric, 'ENCERRADO')
) AS p(nome, data_inicio, data_fim, valor_total, status)
WHERE e.nome = 'Hut8'
  AND NOT EXISTS (
      SELECT 1 FROM public.orcamento_periodo existente
      WHERE existente.empresa_junior_id = e.id AND existente.nome = p.nome
  );

INSERT INTO public.distribuicao_orcamento (orcamento_periodo_id, categoria_id, percentual)
SELECT p.id, c.id, d.percentual
FROM public.orcamento_periodo p
JOIN public.empresa_junior e ON e.id = p.empresa_junior_id
CROSS JOIN (VALUES
    ('Eventos', 30.00::numeric),
    ('Escritório', 25.00::numeric),
    ('Servidores', 20.00::numeric),
    ('Marketing', 15.00::numeric),
    ('Capacitação', 10.00::numeric)
) AS d(categoria, percentual)
JOIN public.categoria_orcamentaria c
  ON c.empresa_junior_id = e.id AND c.nome = d.categoria
WHERE e.nome = 'Hut8' AND p.nome = 'SEED | Ciclo atual'
ON CONFLICT (orcamento_periodo_id, categoria_id) DO NOTHING;

INSERT INTO public.subverba (orcamento_periodo_id, categoria_id, nome, valor_reservado)
SELECT p.id, c.id, s.nome, s.valor
FROM public.orcamento_periodo p
JOIN public.empresa_junior e ON e.id = p.empresa_junior_id
CROSS JOIN (VALUES
    ('Eventos', 'SEED | Oficinas', 1200.00::numeric),
    ('Eventos', 'SEED | Integracao', 900.00::numeric),
    ('Escritório', 'SEED | Materiais', 1000.00::numeric),
    ('Escritório', 'SEED | Equipamentos', 1200.00::numeric),
    ('Servidores', 'SEED | Cloud', 1400.00::numeric),
    ('Servidores', 'SEED | Dominios', 500.00::numeric),
    ('Marketing', 'SEED | Campanhas', 1000.00::numeric),
    ('Capacitação', 'SEED | Cursos', 600.00::numeric)
) AS s(categoria, nome, valor)
JOIN public.categoria_orcamentaria c
  ON c.empresa_junior_id = e.id AND c.nome = s.categoria
JOIN public.distribuicao_orcamento d
  ON d.orcamento_periodo_id = p.id AND d.categoria_id = c.id
WHERE e.nome = 'Hut8' AND p.nome = 'SEED | Ciclo atual'
ON CONFLICT (orcamento_periodo_id, categoria_id, nome) DO NOTHING;

INSERT INTO public.solicitacao_orcamento (
    solicitante_id, orcamento_periodo_id, categoria_id, titulo, descricao,
    valor_solicitado, arquivo_ref, status, avaliado_por_id,
    justificativa_decisao, data_decisao, criado_em
)
SELECT r.solicitante, p.id, c.id, r.titulo, r.descricao, r.valor,
       NULL, r.status, r.avaliador, r.justificativa,
       CASE WHEN r.status IN ('APROVADO', 'REJEITADO')
            THEN CURRENT_TIMESTAMP - r.dias_decisao * INTERVAL '1 day'
            ELSE NULL END,
       CURRENT_TIMESTAMP - r.dias_criacao * INTERVAL '1 day'
FROM public.empresa_junior e
JOIN public.orcamento_periodo p
  ON p.empresa_junior_id = e.id AND p.nome = 'SEED | Ciclo atual'
CROSS JOIN (VALUES
    ('28910003', 'Eventos', 'SEED | Encontro de integracao', 'Espaco e alimentacao para atividade de integracao da equipe.', 780.00::numeric, 'PENDENTE', NULL::varchar, NULL::text, 2, 0),
    ('28910004', 'Marketing', 'SEED | Materiais de divulgacao', 'Producao de materiais para divulgacao do projeto estudantil.', 540.00::numeric, 'EM_ANALISE', '28910001'::varchar, NULL::text, 8, 1),
    ('28910005', 'Capacitação', 'SEED | Curso de gestao', 'Inscricao em curso de gestao de projetos para a equipe.', 420.00::numeric, 'APROVADO', '28910001'::varchar, 'Aprovado para o ciclo atual.', 20, 7),
    ('28910006', 'Escritório', 'SEED | Acessorios de trabalho', 'Compra de acessorios para as estacoes de trabalho.', 315.50::numeric, 'REJEITADO', '28910002'::varchar, 'Reavaliar no proximo periodo orcamentario.', 25, 12),
    ('28910003', 'Servidores', 'SEED | Ambiente de homologacao', 'Recursos temporarios para testes integrados.', 890.00::numeric, 'APROVADO', '28910002'::varchar, 'Aprovado para homologacao.', 31, 40),
    ('28910004', 'Eventos', 'SEED | Palestra tecnica', 'Custos operacionais de uma palestra tecnica aberta.', 650.00::numeric, 'PENDENTE', NULL::varchar, NULL::text, 1, 0),
    ('28910005', 'Marketing', 'SEED | Midia de campanha', 'Impulsionamento de campanha de captacao de clientes.', 275.00::numeric, 'EM_ANALISE', '28910001'::varchar, NULL::text, 4, 2),
    ('28910006', 'Capacitação', 'SEED | Workshop de UX', 'Workshop introdutorio de experiencia do usuario.', 360.00::numeric, 'PENDENTE', NULL::varchar, NULL::text, 3, 0)
) AS r(solicitante, categoria, titulo, descricao, valor, status, avaliador, justificativa, dias_criacao, dias_decisao)
JOIN public.usuario solicitante ON solicitante.matricula = r.solicitante
JOIN public.categoria_orcamentaria c
  ON c.empresa_junior_id = e.id AND c.nome = r.categoria
WHERE e.nome = 'Hut8'
  AND NOT EXISTS (
      SELECT 1 FROM public.solicitacao_orcamento existente
      WHERE existente.solicitante_id = r.solicitante
        AND existente.titulo = r.titulo
  );

INSERT INTO public.projeto (empresa_junior_id, squad_id, nome, descricao, status)
SELECT e.id, s.id, p.nome, p.descricao, p.status
FROM public.empresa_junior e
CROSS JOIN (VALUES
    ('SEED | Plataforma Aurora', 'Portal web para atendimento e operacoes.', 'ATIVO', 'SEED-TEC'),
    ('SEED | Marca Horizonte', 'Identidade visual e materiais digitais.', 'ATIVO', 'SEED-DES'),
    ('SEED | Dados Boreal', 'Painel de indicadores e analise de dados.', 'CONCLUIDO', 'SEED-TEC'),
    ('SEED | Operacao Nexo', 'Consultoria de processos e operacoes.', 'ATIVO', 'SEED-NEG'),
    ('SEED | Site Legado', 'Projeto encerrado para demonstracao historica.', 'CANCELADO', 'SEED-DES')
) AS p(nome, descricao, status, squad)
LEFT JOIN public.squad s
  ON s.empresa_junior_id = e.id AND s.nome = p.squad
WHERE e.nome = 'Hut8'
  AND NOT EXISTS (
      SELECT 1 FROM public.projeto existente
      WHERE existente.empresa_junior_id = e.id AND existente.nome = p.nome
  );

INSERT INTO public.contrato (
    projeto_id, cliente_nome, arquivo_ref, valor_total, data_inicio, data_fim, status
)
SELECT p.id, c.cliente, NULL, c.valor, c.inicio, c.fim, c.status
FROM public.empresa_junior e
CROSS JOIN (VALUES
    ('SEED | Plataforma Aurora', 'Cliente Aurora Seed', 3600.00::numeric, CURRENT_DATE - 45, CURRENT_DATE + 135, 'ATIVO'),
    ('SEED | Marca Horizonte', 'Cliente Horizonte Seed', 2400.00::numeric, CURRENT_DATE - 100, CURRENT_DATE + 20, 'ATIVO'),
    ('SEED | Dados Boreal', 'Cliente Boreal Seed', 5100.00::numeric, CURRENT_DATE - 250, CURRENT_DATE - 80, 'ENCERRADO'),
    ('SEED | Operacao Nexo', 'Cliente Nexo Seed', 1800.00::numeric, CURRENT_DATE + 10, CURRENT_DATE + 100, 'RASCUNHO'),
    ('SEED | Site Legado', 'Cliente Legado Seed', 900.00::numeric, CURRENT_DATE - 500, CURRENT_DATE - 350, 'RESCINDIDO')
) AS c(projeto, cliente, valor, inicio, fim, status)
JOIN public.projeto p
  ON p.empresa_junior_id = e.id AND p.nome = c.projeto
WHERE e.nome = 'Hut8'
  AND NOT EXISTS (
      SELECT 1 FROM public.contrato existente
      WHERE existente.projeto_id = p.id AND existente.cliente_nome = c.cliente
  );

INSERT INTO public.prestacao (contrato_id, numero, valor, data_vencimento, status)
SELECT c.id, p.numero, p.valor, p.vencimento, p.status
FROM public.empresa_junior e
CROSS JOIN (VALUES
    ('SEED | Plataforma Aurora', 'Cliente Aurora Seed', 1, 1200.00::numeric, CURRENT_DATE - 25, 'PAGA'),
    ('SEED | Plataforma Aurora', 'Cliente Aurora Seed', 2, 1200.00::numeric, CURRENT_DATE + 35, 'PENDENTE'),
    ('SEED | Plataforma Aurora', 'Cliente Aurora Seed', 3, 1200.00::numeric, CURRENT_DATE + 95, 'PENDENTE'),
    ('SEED | Marca Horizonte', 'Cliente Horizonte Seed', 1, 1200.00::numeric, CURRENT_DATE - 55, 'PAGA'),
    ('SEED | Marca Horizonte', 'Cliente Horizonte Seed', 2, 1200.00::numeric, CURRENT_DATE + 5, 'PENDENTE'),
    ('SEED | Dados Boreal', 'Cliente Boreal Seed', 1, 1700.00::numeric, CURRENT_DATE - 210, 'PAGA'),
    ('SEED | Dados Boreal', 'Cliente Boreal Seed', 2, 1700.00::numeric, CURRENT_DATE - 150, 'PAGA'),
    ('SEED | Dados Boreal', 'Cliente Boreal Seed', 3, 1700.00::numeric, CURRENT_DATE - 90, 'PAGA'),
    ('SEED | Operacao Nexo', 'Cliente Nexo Seed', 1, 900.00::numeric, CURRENT_DATE + 40, 'PENDENTE'),
    ('SEED | Operacao Nexo', 'Cliente Nexo Seed', 2, 900.00::numeric, CURRENT_DATE + 85, 'PENDENTE'),
    ('SEED | Site Legado', 'Cliente Legado Seed', 1, 450.00::numeric, CURRENT_DATE - 450, 'PAGA'),
    ('SEED | Site Legado', 'Cliente Legado Seed', 2, 450.00::numeric, CURRENT_DATE - 390, 'CANCELADA')
) AS p(projeto, cliente, numero, valor, vencimento, status)
JOIN public.projeto projeto
  ON projeto.empresa_junior_id = e.id AND projeto.nome = p.projeto
JOIN public.contrato c
  ON c.projeto_id = projeto.id AND c.cliente_nome = p.cliente
WHERE e.nome = 'Hut8'
ON CONFLICT (contrato_id, numero) DO UPDATE SET
    valor = EXCLUDED.valor,
    data_vencimento = EXCLUDED.data_vencimento,
    status = EXCLUDED.status;

INSERT INTO public.transacao (
    caixa_id, registrado_por_id, projeto_id, prestacao_id, descricao,
    tipo, categoria_transacao, valor, data_movimento
)
SELECT caixa.id, '28910001', projeto.id, prestacao.id,
       'SEED | Receita | ' || projeto.nome || ' | Parcela ' || prestacao.numero,
       'RECEITA', 'VENDA', prestacao.valor, prestacao.data_vencimento
FROM public.empresa_junior e
JOIN public.caixa caixa
  ON caixa.empresa_junior_id = e.id AND caixa.nome = 'Caixa Geral'
JOIN public.projeto projeto ON projeto.empresa_junior_id = e.id
JOIN public.contrato contrato ON contrato.projeto_id = projeto.id
JOIN public.prestacao prestacao ON prestacao.contrato_id = contrato.id
WHERE e.nome = 'Hut8'
  AND projeto.nome LIKE 'SEED | %'
  AND prestacao.status = 'PAGA'
  AND NOT EXISTS (
      SELECT 1 FROM public.transacao existente
      WHERE existente.descricao =
            'SEED | Receita | ' || projeto.nome || ' | Parcela ' || prestacao.numero
  );

INSERT INTO public.transacao (
    caixa_id, registrado_por_id, projeto_id, categoria_id, subverba_id,
    descricao, tipo, categoria_transacao, valor, data_movimento
)
SELECT caixa.id, d.autor, projeto.id, categoria.id, subverba.id,
       d.descricao, 'DESPESA', d.natureza, d.valor, CURRENT_DATE - d.dias_atras
FROM public.empresa_junior e
JOIN public.caixa caixa
  ON caixa.empresa_junior_id = e.id AND caixa.nome = 'Caixa Geral'
CROSS JOIN (VALUES
    ('28910003', 'Escritório', 'SEED | Materiais', 'SEED | Material de escritorio', 'OUTROS', 185.40::numeric, 12, 'SEED | Plataforma Aurora'),
    ('28910004', 'Eventos', 'SEED | Oficinas', 'SEED | Insumos de oficina', 'OUTROS', 260.00::numeric, 9, 'SEED | Marca Horizonte'),
    ('28910005', 'Servidores', 'SEED | Cloud', 'SEED | Servicos de nuvem', 'OUTROS', 320.00::numeric, 6, 'SEED | Dados Boreal'),
    ('28910006', 'Marketing', 'SEED | Campanhas', 'SEED | Impressao de materiais', 'OUTROS', 145.90::numeric, 4, 'SEED | Marca Horizonte'),
    ('28910003', 'Capacitação', 'SEED | Cursos', 'SEED | Inscricao em treinamento', 'OUTROS', 390.00::numeric, 3, 'SEED | Operacao Nexo'),
    ('28910004', 'Escritório', 'SEED | Equipamentos', 'SEED | Adaptadores e perifericos', 'OUTROS', 278.50::numeric, 2, 'SEED | Plataforma Aurora'),
    ('28910005', 'Eventos', 'SEED | Integracao', 'SEED | Cafe para reuniao', 'ALIMENTOS', 96.30::numeric, 1, 'SEED | Operacao Nexo'),
    ('28910006', 'Servidores', 'SEED | Dominios', 'SEED | Renovacao de dominio', 'OUTROS', 79.90::numeric, 15, 'SEED | Dados Boreal')
) AS d(autor, categoria, subverba, descricao, natureza, valor, dias_atras, projeto)
JOIN public.usuario autor ON autor.matricula = d.autor
JOIN public.categoria_orcamentaria categoria
  ON categoria.empresa_junior_id = e.id AND categoria.nome = d.categoria
JOIN public.orcamento_periodo periodo
  ON periodo.empresa_junior_id = e.id AND periodo.nome = 'SEED | Ciclo atual'
JOIN public.subverba subverba
  ON subverba.orcamento_periodo_id = periodo.id
 AND subverba.categoria_id = categoria.id
 AND subverba.nome = d.subverba
LEFT JOIN public.projeto projeto
  ON projeto.empresa_junior_id = e.id AND projeto.nome = d.projeto
WHERE e.nome = 'Hut8'
  AND NOT EXISTS (
      SELECT 1 FROM public.transacao existente
      WHERE existente.descricao = d.descricao
  );

INSERT INTO public.comprovante (
    prestacao_id, tipo, arquivo_ref, numero_nota_fiscal, valor, data_documento
)
SELECT prestacao.id, 'COMPROVANTE_PAGAMENTO',
       'seed/comprovantes/' || replace(projeto.nome, ' ', '-') || '-parcela-' || prestacao.numero || '.pdf',
       'SEED-' || projeto.id || '-' || prestacao.numero,
       prestacao.valor, prestacao.data_vencimento
FROM public.empresa_junior e
JOIN public.projeto projeto ON projeto.empresa_junior_id = e.id
JOIN public.contrato contrato ON contrato.projeto_id = projeto.id
JOIN public.prestacao prestacao ON prestacao.contrato_id = contrato.id
WHERE e.nome = 'Hut8'
  AND projeto.nome LIKE 'SEED | %'
  AND prestacao.status = 'PAGA'
  AND NOT EXISTS (
      SELECT 1 FROM public.comprovante existente
      WHERE existente.prestacao_id = prestacao.id
  );

INSERT INTO public.comprovante (
    transacao_id, tipo, arquivo_ref, numero_nota_fiscal, valor, data_documento
)
SELECT transacao.id, 'NOTA_FISCAL',
       'seed/comprovantes/' || transacao.id || '-despesa.pdf',
       'SEED-EXP-' || transacao.id,
       transacao.valor, transacao.data_movimento
FROM public.transacao transacao
WHERE transacao.descricao LIKE 'SEED | %'
  AND transacao.tipo = 'DESPESA'
  AND NOT EXISTS (
      SELECT 1 FROM public.comprovante existente
      WHERE existente.transacao_id = transacao.id
  );

COMMIT;

