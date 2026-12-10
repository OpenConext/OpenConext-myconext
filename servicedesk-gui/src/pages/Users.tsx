import { useEffect, useRef, useState } from 'react';
import { useNavigate } from 'react-router-dom';

import {
    CaretDownIcon,
    CaretUpDownIcon,
    CheckCircleIcon,
    DeviceMobileSpeakerIcon,
    KeyIcon,
    ListMagnifyingGlassIcon,
    MagnifyingGlassIcon,
    PasswordIcon,
    ProhibitIcon,
    XCircleIcon,
    XIcon,
} from '@phosphor-icons/react';
import {
    Badge,
    Button,
    DropdownMenu,
    DropdownMenuCheckboxItem,
    DropdownMenuContent,
    DropdownMenuRadioGroup,
    DropdownMenuRadioItem,
    DropdownMenuTrigger,
    Empty,
    EmptyContent,
    EmptyDescription,
    EmptyHeader,
    EmptyMedia,
    EmptyTitle,
    InputGroup,
    InputGroupAddon,
    InputGroupInput,
    Pagination,
    PaginationContent,
    PaginationEllipsis,
    PaginationItem,
    PaginationLink,
    PaginationNext,
    PaginationPrevious,
    Table,
    TableBody,
    TableCell,
    TableHead,
    TableHeader,
    TableRow,
    Tooltip,
    TooltipContent,
    TooltipProvider,
    TooltipTrigger,
} from '@surfnet/curve-react';

import {
    type ServiceDeskUserSearchResult,
    type UserSearchParams,
    getRoles,
    searchUsers,
} from '../api';
import { PageHeader } from '../components/PageHeader';
import I18n from '../locale/I18n';
import './Users.scss';

const PAGE_SIZE = 10;
const SEARCH_DEBOUNCE_MS = 300;
const MFA_METHODS = ['app', 'passkey', 'password'];
const NOT_LINKED = 'none';
const AFFILIATIONS = [
    'student',
    'employee',
    'faculty',
    'member',
    'affiliate',
    'alum',
    NOT_LINKED,
];

type Sort = NonNullable<UserSearchParams['sort']>;
type BlockedFilter = 'all' | 'blocked' | 'notBlocked';

// the page numbers to show: always the first and last page, and the pages around the current one
const pageItems = (current: number, pageCount: number): (number | null)[] => {
    if (pageCount <= 7) {
        return Array.from({ length: pageCount }, (_, index) => index);
    }
    const pages = new Set(
        [0, pageCount - 1, current - 1, current, current + 1].filter(
            (page) => page >= 0 && page < pageCount,
        ),
    );
    const sorted = [...pages].sort((a, b) => a - b);
    return sorted.flatMap((page, index) =>
        index > 0 && page - sorted[index - 1] > 1 ? [null, page] : [page],
    );
};

const affiliationLabel = (affiliation: string) => {
    const key = affiliation.split('@')[0].toLowerCase();
    return I18n.t(`users.affiliation.${key}`, { defaultValue: key });
};

const mfaLabel = (method: string) => I18n.t(`users.mfa.${method}`);

const affiliationOptionLabel = (option: string) =>
    option === NOT_LINKED
        ? I18n.t('users.notLinked')
        : affiliationLabel(option);

// a user can't both be not linked and have an affiliation, so the latest choice replaces the other
const exclusiveAffiliations = (selected: string[]) => {
    const latest = selected[selected.length - 1];
    return latest === NOT_LINKED
        ? [NOT_LINKED]
        : selected.filter((affiliation) => affiliation !== NOT_LINKED);
};

// staff and employee, with or without a scope, have the same label
const affiliationLabels = (affiliations: string[]) => [
    ...new Set(affiliations.map(affiliationLabel)),
];

type FilterMenuProps = {
    label: string;
    options: string[];
    selected: string[];
    optionLabel: (option: string) => string;
    onChange: (selected: string[]) => void;
};

// a filter in which several options can be selected
const FilterMenu = ({
    label,
    options,
    selected,
    optionLabel,
    onChange,
}: FilterMenuProps) => (
    <DropdownMenu>
        <DropdownMenuTrigger
            disabled={options.length === 0}
            render={<Button variant="outline" className="users__filter" />}
        >
            {label}
            {selected.length > 0 && (
                <Badge variant="info">{selected.length}</Badge>
            )}
            <CaretDownIcon />
        </DropdownMenuTrigger>
        <DropdownMenuContent align="start" className="users__filter-options">
            {options.map((option) => (
                <DropdownMenuCheckboxItem
                    key={option}
                    checked={selected.includes(option)}
                    onCheckedChange={(checked) =>
                        onChange(
                            checked
                                ? [...selected, option]
                                : selected.filter((value) => value !== option),
                        )
                    }
                >
                    {optionLabel(option)}
                </DropdownMenuCheckboxItem>
            ))}
        </DropdownMenuContent>
    </DropdownMenu>
);

export const Users = () => {
    const navigate = useNavigate();
    const [searchText, setSearchText] = useState('');
    const [query, setQuery] = useState('');
    const [mfa, setMfa] = useState<string[]>([]);
    const [affiliation, setAffiliation] = useState<string[]>([]);
    const [role, setRole] = useState<string[]>([]);
    const [roles, setRoles] = useState<string[]>([]);
    const [blocked, setBlocked] = useState<BlockedFilter>('all');
    const [sort, setSort] = useState<Sort>('name');
    const [direction, setDirection] = useState<'asc' | 'desc'>('asc');
    const [page, setPage] = useState(0);
    const [result, setResult] = useState<ServiceDeskUserSearchResult | null>(
        null,
    );
    const [failed, setFailed] = useState(false);
    const request = useRef(0);

    // wait with searching until the user stops typing
    useEffect(() => {
        const timeout = setTimeout(() => {
            setQuery(searchText.trim());
            setPage(0);
        }, SEARCH_DEBOUNCE_MS);
        return () => clearTimeout(timeout);
    }, [searchText]);

    useEffect(() => {
        const load = async () => {
            try {
                setRoles(await getRoles());
            } catch {
                // without roles the role filter is disabled
                setRoles([]);
            }
        };
        void load();
    }, []);

    useEffect(() => {
        const current = ++request.current;
        const load = async () => {
            try {
                const response = await searchUsers({
                    query,
                    mfa,
                    affiliation,
                    role,
                    blocked:
                        blocked === 'all' ? undefined : blocked === 'blocked',
                    sort,
                    direction,
                    page,
                    size: PAGE_SIZE,
                });
                // ignore the response of an outdated search
                if (current === request.current) {
                    setResult(response);
                    setFailed(false);
                }
            } catch {
                if (current === request.current) {
                    setFailed(true);
                }
            }
        };
        void load();
    }, [query, mfa, affiliation, role, blocked, sort, direction, page]);

    const changeFilter =
        (setFilter: (selected: string[]) => void) => (selected: string[]) => {
            setFilter(selected);
            setPage(0);
        };

    const changeBlocked = (value: BlockedFilter) => {
        setBlocked(value);
        setPage(0);
    };

    // clears the search field as well as the filters
    const clearFilters = () => {
        setSearchText('');
        setQuery('');
        setMfa([]);
        setAffiliation([]);
        setRole([]);
        changeBlocked('all');
    };

    // the selected options of a filter, each of which can be removed
    const selectedOptions = (
        filter: string,
        selected: string[],
        optionLabel: (option: string) => string,
        setFilter: (selected: string[]) => void,
    ) =>
        selected.map((option) => ({
            key: `${filter}-${option}`,
            label: optionLabel(option),
            remove: () =>
                changeFilter(setFilter)(
                    selected.filter((value) => value !== option),
                ),
        }));

    const activeFilters = [
        ...selectedOptions('mfa', mfa, mfaLabel, setMfa),
        ...selectedOptions(
            'affiliation',
            affiliation,
            affiliationOptionLabel,
            setAffiliation,
        ),
        ...selectedOptions('role', role, (option) => option, setRole),
        ...(blocked === 'all'
            ? []
            : [
                  {
                      key: 'blocked',
                      label: I18n.t(`users.${blocked}`),
                      remove: () => changeBlocked('all'),
                  },
              ]),
    ];

    const sortBy = (column: Sort) => {
        if (column === sort) {
            setDirection(direction === 'asc' ? 'desc' : 'asc');
        } else {
            setSort(column);
            setDirection('asc');
        }
        setPage(0);
    };

    const sortableHead = (column: Sort, label: string) => (
        <TableHead
            className={`users__column--${column}`}
            aria-sort={
                sort === column
                    ? direction === 'asc'
                        ? 'ascending'
                        : 'descending'
                    : 'none'
            }
        >
            <button
                type="button"
                className="users__sort"
                onClick={() => sortBy(column)}
            >
                {label}
                <CaretUpDownIcon />
            </button>
        </TableHead>
    );

    const numberFormat = new Intl.NumberFormat(I18n.locale);
    const total = result?.total ?? 0;
    const pageCount = Math.max(1, Math.ceil(total / PAGE_SIZE));

    return (
        <main className="page-main users">
            <PageHeader wide subtitle={I18n.t('users.description')}>
                {I18n.t('users.title')}
            </PageHeader>
            <div className="users__content">
                <div className="users__filters">
                    <InputGroup className="users__search">
                        <InputGroupInput
                            type="search"
                            value={searchText}
                            aria-label={I18n.t('users.search')}
                            placeholder={I18n.t('users.search')}
                            onChange={(e) => setSearchText(e.target.value)}
                        />
                        <InputGroupAddon align="inline-end">
                            <MagnifyingGlassIcon />
                        </InputGroupAddon>
                    </InputGroup>
                    <FilterMenu
                        label={I18n.t('users.mfaFilter')}
                        options={MFA_METHODS}
                        selected={mfa}
                        optionLabel={mfaLabel}
                        onChange={changeFilter(setMfa)}
                    />
                    <FilterMenu
                        label={I18n.t('users.affiliationFilter')}
                        options={AFFILIATIONS}
                        selected={affiliation}
                        optionLabel={affiliationOptionLabel}
                        onChange={(selected) =>
                            changeFilter(setAffiliation)(
                                exclusiveAffiliations(selected),
                            )
                        }
                    />
                    <FilterMenu
                        label={I18n.t('users.roleFilter')}
                        options={roles}
                        selected={role}
                        optionLabel={(option) => option}
                        onChange={changeFilter(setRole)}
                    />
                    <DropdownMenu>
                        <DropdownMenuTrigger
                            render={
                                <Button
                                    variant="outline"
                                    className="users__filter"
                                />
                            }
                        >
                            {I18n.t(
                                blocked === 'all'
                                    ? 'users.allUsers'
                                    : `users.${blocked}`,
                            )}
                            <CaretDownIcon />
                        </DropdownMenuTrigger>
                        <DropdownMenuContent align="start">
                            <DropdownMenuRadioGroup
                                value={blocked}
                                onValueChange={(value) =>
                                    changeBlocked(value as BlockedFilter)
                                }
                            >
                                <DropdownMenuRadioItem value="all">
                                    {I18n.t('users.allUsers')}
                                </DropdownMenuRadioItem>
                                <DropdownMenuRadioItem value="blocked">
                                    {I18n.t('users.blocked')}
                                </DropdownMenuRadioItem>
                                <DropdownMenuRadioItem value="notBlocked">
                                    {I18n.t('users.notBlocked')}
                                </DropdownMenuRadioItem>
                            </DropdownMenuRadioGroup>
                        </DropdownMenuContent>
                    </DropdownMenu>
                </div>

                {activeFilters.length > 0 && (
                    <div className="users__active-filters">
                        <span className="users__active-label">
                            {I18n.t('users.activeFilters')}
                        </span>
                        {activeFilters.map((filter) => (
                            <Badge
                                key={filter.key}
                                className="users__active-filter"
                            >
                                <span>{filter.label}</span>
                                <button
                                    type="button"
                                    className="users__remove-filter"
                                    aria-label={I18n.t('users.removeFilter', {
                                        filter: filter.label,
                                    })}
                                    onClick={filter.remove}
                                >
                                    <XIcon />
                                </button>
                            </Badge>
                        ))}
                        <Button
                            variant="link"
                            className="users__clear-filters"
                            onClick={clearFilters}
                        >
                            {I18n.t('users.clearFilters')}
                        </Button>
                        {result && (
                            <span className="users__result-count">
                                {I18n.t('users.resultCount', {
                                    count: total,
                                    formatted: numberFormat.format(total),
                                })}
                            </span>
                        )}
                    </div>
                )}

                <TooltipProvider>
                    <Table className="users__table">
                        <TableHeader>
                            <TableRow>
                                {sortableHead(
                                    'name',
                                    I18n.t('users.columns.name'),
                                )}
                                {sortableHead(
                                    'email',
                                    I18n.t('users.columns.email'),
                                )}
                                <TableHead className="users__column--mfa">
                                    {I18n.t('users.columns.mfa')}
                                </TableHead>
                                <TableHead className="users__column--affiliations">
                                    {I18n.t('users.columns.affiliations')}
                                </TableHead>
                                <TableHead className="users__column--roles">
                                    {I18n.t('users.columns.roles')}
                                </TableHead>
                                <TableHead className="users__column--id">
                                    {I18n.t('users.columns.id')}
                                </TableHead>
                            </TableRow>
                        </TableHeader>
                        <TableBody>
                            {result?.users.map((user) => (
                                <TableRow
                                    key={user.id}
                                    className="users__row"
                                    tabIndex={0}
                                    onClick={() =>
                                        navigate(`/users/${user.id}`)
                                    }
                                    onKeyDown={(event) => {
                                        if (event.key === 'Enter') {
                                            navigate(`/users/${user.id}`);
                                        }
                                    }}
                                >
                                    <TableCell
                                        className="users__name"
                                        data-label={I18n.t('users.columns.name')}
                                    >
                                        <Tooltip>
                                            <TooltipTrigger
                                                render={<span />}
                                                className="users__name-text"
                                            >
                                                {user.blocked && (
                                                    <ProhibitIcon
                                                        className="users__blocked"
                                                        aria-label={I18n.t(
                                                            'users.blockedUser',
                                                        )}
                                                    />
                                                )}
                                                <span>{user.name}</span>
                                            </TooltipTrigger>
                                            <TooltipContent>
                                                {user.name}
                                            </TooltipContent>
                                        </Tooltip>
                                    </TableCell>
                                    <TableCell
                                        className="users__email"
                                        data-label={I18n.t('users.columns.email')}
                                        title={user.email}
                                    >
                                        {user.email}
                                    </TableCell>
                                    <TableCell data-label={I18n.t('users.columns.mfa')}>
                                        <div className="users__badges">
                                            {user.mfaMethods.length === 0
                                                ? '–'
                                                : user.mfaMethods.map(
                                                      (method) => (
                                                          <Badge
                                                              key={method}
                                                              variant="info"
                                                          >
                                                              {method ===
                                                              'app' ? (
                                                                  <DeviceMobileSpeakerIcon />
                                                              ) : method ===
                                                                'password' ? (
                                                                  <PasswordIcon />
                                                              ) : (
                                                                  <KeyIcon />
                                                              )}
                                                              {I18n.t(
                                                                  `users.mfa.${method}`,
                                                              )}
                                                          </Badge>
                                                      ),
                                                  )}
                                        </div>
                                    </TableCell>
                                    <TableCell data-label={I18n.t('users.columns.affiliations')}>
                                        <div className="users__badges">
                                            {user.affiliations.length === 0 ? (
                                                <Badge variant="outline">
                                                    <XCircleIcon />
                                                    {I18n.t('users.notLinked')}
                                                </Badge>
                                            ) : (
                                                affiliationLabels(
                                                    user.affiliations,
                                                ).map((label) => (
                                                    <Badge
                                                        key={label}
                                                        variant="success"
                                                    >
                                                        <CheckCircleIcon />
                                                        {label}
                                                    </Badge>
                                                ))
                                            )}
                                        </div>
                                    </TableCell>
                                    <TableCell data-label={I18n.t('users.columns.roles')}>
                                        <div className="users__badges">
                                            {user.roles.map((name) => (
                                                <Badge
                                                    key={name}
                                                    variant="info"
                                                    title={name}
                                                >
                                                    <span className="users__role">
                                                        {name}
                                                    </span>
                                                </Badge>
                                            ))}
                                        </div>
                                    </TableCell>
                                    <TableCell
                                        className="users__id"
                                        data-label={I18n.t('users.columns.id')}
                                    >
                                        {user.eduId}
                                    </TableCell>
                                </TableRow>
                            ))}
                            {result && result.users.length === 0 && (
                                <TableRow className="users__zero-row">
                                    <TableCell
                                        colSpan={6}
                                        className="users__zero-cell"
                                    >
                                        <Empty className="users__zero-state">
                                            <EmptyHeader>
                                                <EmptyMedia variant="icon">
                                                    <ListMagnifyingGlassIcon />
                                                </EmptyMedia>
                                                <EmptyTitle>
                                                    {I18n.t('users.empty')}
                                                </EmptyTitle>
                                                <EmptyDescription>
                                                    {I18n.t(
                                                        'users.emptyDescription',
                                                    )}
                                                </EmptyDescription>
                                            </EmptyHeader>
                                            {activeFilters.length === 0 &&
                                                query !== '' && (
                                                    <EmptyContent>
                                                        <Button
                                                            variant="outline"
                                                            onClick={
                                                                clearFilters
                                                            }
                                                        >
                                                            {I18n.t(
                                                                'users.clearFilters',
                                                            )}
                                                            <XCircleIcon />
                                                        </Button>
                                                    </EmptyContent>
                                                )}
                                        </Empty>
                                    </TableCell>
                                </TableRow>
                            )}
                            {failed && (
                                <TableRow>
                                    <TableCell
                                        colSpan={6}
                                        className="users__empty"
                                    >
                                        {I18n.t('users.error')}
                                    </TableCell>
                                </TableRow>
                            )}
                        </TableBody>
                    </Table>
                </TooltipProvider>

                {total > 0 && (
                    <div className="users__pagination">
                        <Pagination className="users__pages">
                            <PaginationContent>
                                <PaginationItem>
                                    <PaginationPrevious
                                        text={I18n.t('users.previous')}
                                        aria-disabled={page === 0}
                                        onClick={() =>
                                            setPage((current) =>
                                                Math.max(0, current - 1),
                                            )
                                        }
                                    />
                                </PaginationItem>
                                {pageItems(page, pageCount).map(
                                    (item, index) => (
                                        <PaginationItem
                                            key={item ?? `gap-${index}`}
                                        >
                                            {item === null ? (
                                                <PaginationEllipsis
                                                    srOnlyText={I18n.t(
                                                        'users.morePages',
                                                    )}
                                                />
                                            ) : (
                                                <PaginationLink
                                                    isActive={item === page}
                                                    onClick={() =>
                                                        setPage(item)
                                                    }
                                                >
                                                    {item + 1}
                                                </PaginationLink>
                                            )}
                                        </PaginationItem>
                                    ),
                                )}
                                <PaginationItem>
                                    <PaginationNext
                                        text={I18n.t('users.next')}
                                        aria-disabled={page >= pageCount - 1}
                                        onClick={() =>
                                            setPage((current) =>
                                                Math.min(
                                                    pageCount - 1,
                                                    current + 1,
                                                ),
                                            )
                                        }
                                    />
                                </PaginationItem>
                            </PaginationContent>
                        </Pagination>
                        <span className="users__summary">
                            {I18n.t('users.summary', {
                                from: numberFormat.format(page * PAGE_SIZE + 1),
                                to: numberFormat.format(
                                    Math.min(total, (page + 1) * PAGE_SIZE),
                                ),
                                total: numberFormat.format(total),
                            })}
                        </span>
                    </div>
                )}
            </div>
        </main>
    );
};
